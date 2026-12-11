package com.jhdev.github.sync

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.jhdev.github.MainActivity
import com.jhdev.github.R
import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.ArtifactWorkflowRunDto
import com.jhdev.github.data.remote.PagesDto
import com.jhdev.github.data.remote.ReleaseAssetDto
import com.jhdev.github.data.remote.WorkflowRunDto
import com.jhdev.github.data.repository.GitHubEcosystemRepository
import com.jhdev.github.data.repository.GitHubRepository
import com.jhdev.github.util.AndroidApkMetadataReader
import com.jhdev.github.util.ApkBuildFilterHelper
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.ErrorDiagnosticsBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class TransferForegroundService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val activeRunningTransfers = ConcurrentHashMap<String, ActiveTransferStatus>()
  private val activeJobs = ConcurrentHashMap<String, Job>()
  private val notificationLock = Any()

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    ensureNotificationChannels()
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    activeJobs.values.forEach { it.cancel() }
    activeJobs.clear()
    val snapshot = activeRunningTransfers.values.toList()
    activeRunningTransfers.clear()
    snapshot.forEach { status ->
      val notifId = completionIdSeq.incrementAndGet()
      TransferProgressBus.complete(
        id = status.id,
        success = false,
        finalMessage = "Background time limit reached. Tap to resume.",
        completionNotifId = notifId,
      )
      postCompletionNotification(
        notifId = notifId,
        title = "${status.title} Paused",
        message = "Android paused long background work. Tap to reopen.",
        destination = status.sourceDestination,
        success = false,
      )
    }
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID_PROGRESS)
    stopSelf(startId)
  }

  override fun onDestroy() {
    activeJobs.values.forEach { it.cancel() }
    activeJobs.clear()
    activeRunningTransfers.clear()
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent == null) {
      stopSelfIfIdle()
      return START_NOT_STICKY
    }

    val action = intent.action.orEmpty()
    if (action == ACTION_STOP_MONITOR_APK_BUILD) {
      val owner = intent.getStringExtra(EXTRA_OWNER).orEmpty()
      val repo = intent.getStringExtra(EXTRA_REPO).orEmpty()
      val specificId = intent.getStringExtra(EXTRA_TRANSFER_ID)
      val prefix = "monitor:$owner/$repo"
      val matching = TransferProgressBus.activeTransfers.value.filter {
        it.isRunning && it.actionKind == TransferActionKind.MONITOR_APK_BUILD &&
          (if (!specificId.isNullOrBlank()) it.id == specificId else it.actionKey.startsWith(prefix))
      }
      matching.forEach { running ->
        activeJobs.remove(running.id)?.cancel()
        activeRunningTransfers.remove(running.id)
        cancelPerTaskNotification(running.id)
        TransferProgressBus.dismiss(running.id)
      }
      refreshForegroundOrStop()
      return START_NOT_STICKY
    }

    val owner = intent.getStringExtra(EXTRA_OWNER).orEmpty()
    val repo = intent.getStringExtra(EXTRA_REPO).orEmpty()
    val actionKind = resolveActionKind(action)
    val actionKey = intent.getStringExtra(EXTRA_ACTION_KEY).orEmpty()

    // Deduplicate active APK monitor / one-tap build jobs for the same repo/workflow
    if ((action == ACTION_MONITOR_APK_BUILD || action == ACTION_ONE_TAP_BUILD_AND_INSTALL) && actionKey.isNotBlank()) {
      val repoPrefix = "monitor:$owner/$repo"
      val existing = if (action == ACTION_ONE_TAP_BUILD_AND_INSTALL) {
        TransferProgressBus.activeTransfers.value.lastOrNull {
          it.isRunning && it.actionKind == TransferActionKind.MONITOR_APK_BUILD && it.actionKey.startsWith(repoPrefix)
        }
      } else {
        TransferProgressBus.findRunningByActionKey(actionKey)
          ?: TransferProgressBus.findRunningByActionKey(repoPrefix)
      }
      if (existing != null && activeJobs[existing.id]?.isActive == true) {
        startOrRefreshForeground(existing)
        return START_NOT_STICKY
      }
    }

    val transferId = intent.getStringExtra(EXTRA_TRANSFER_ID)?.takeIf { it.isNotBlank() }
      ?: UUID.randomUUID().toString()

    val sourceDest = TransferDestination(
      targetTab = intent.getIntExtra(EXTRA_SRC_TAB, 1),
      owner = owner.ifBlank { null },
      repo = repo.ifBlank { null },
      detailTab = intent.getIntExtra(EXTRA_SRC_DETAIL_TAB, 0),
    )

    val initialTitle = resolveInitialTitle(action, intent, owner, repo)
    val initialStage = resolveInitialStage(action)
    val direction = resolveDirection(action)

    val initialStatus = ActiveTransferStatus(
      id = transferId,
      title = initialTitle,
      stageDetail = initialStage,
      progressPercent = 4,
      direction = direction,
      isRunning = true,
      isSuccess = null,
      sourceDestination = sourceDest,
      completionDestination = sourceDest,
      actionKind = actionKind,
      actionKey = actionKey,
    )

    activeRunningTransfers[transferId] = initialStatus
    TransferProgressBus.start(initialStatus)
    startOrRefreshForeground(initialStatus)

    val job = serviceScope.launch {
      val repoStore = GitHubRepository.getInstance(applicationContext)
      val ecoStore = GitHubEcosystemRepository(applicationContext)
      try {
        when (action) {
          ACTION_IMPORT_ZIP_NEW_REPO -> {
            val zipUri = extractUri(intent) ?: throw IllegalStateException("Missing ZIP URI.")
            val repoName = intent.getStringExtra(EXTRA_REPO_NAME).orEmpty()
            val desc = intent.getStringExtra(EXTRA_DESC).orEmpty()
            val isPriv = intent.getBooleanExtra(EXTRA_IS_PRIVATE, false)
            val commitMsg = intent.getStringExtra(EXTRA_COMMIT_MSG).orEmpty()

            val res = repoStore.importZipToNewRepository(zipUri, repoName, desc, isPriv, commitMsg) { pct, stage ->
              emitProgress(transferId, pct, stage)
            }
            val (createdRepo, fileCount) = res.getOrThrow()
            val finalDest = TransferDestination(
              targetTab = 0,
              owner = createdRepo.ownerLogin,
              repo = createdRepo.name,
              detailTab = 1,
            )
            finishTransfer(
              id = transferId,
              success = true,
              title = "Import Complete (100%)",
              message = "Uploaded $fileCount files to ${createdRepo.fullName}. Tap to open.",
              destination = finalDest,
            )
          }

          ACTION_IMPORT_ZIP_EXISTING -> {
            val zipUri = extractUri(intent) ?: throw IllegalStateException("Missing ZIP URI.")
            val branch = intent.getStringExtra(EXTRA_BRANCH).orEmpty()
            val commitMsg = intent.getStringExtra(EXTRA_COMMIT_MSG).orEmpty()

            val res = repoStore.importZipToExistingRepository(zipUri, owner, repo, branch, commitMsg) { pct, stage ->
              emitProgress(transferId, pct, stage)
            }
            val count = res.getOrThrow()
            val finalDest = TransferDestination(
              targetTab = 0,
              owner = owner,
              repo = repo,
              detailTab = 1,
            )
            finishTransfer(
              id = transferId,
              success = true,
              title = "Merge Complete (100%)",
              message = "Uploaded $count files to $owner/$repo ($branch). Tap to view.",
              destination = finalDest,
            )
          }

          ACTION_EXPORT_REPO_ZIP -> {
            val destUri = extractUri(intent) ?: throw IllegalStateException("Missing export URI.")
            val branch = intent.getStringExtra(EXTRA_BRANCH).orEmpty()

            val res = repoStore.exportRepoZipToUri(owner, repo, branch, destUri) { pct, stage ->
              emitProgress(transferId, pct, stage)
            }
            val bytes = res.getOrThrow()
            val kb = (bytes / 1024L).coerceAtLeast(1L)
            finishTransfer(
              id = transferId,
              success = true,
              title = "ZIP Export Complete (100%)",
              message = "Saved $repo ($branch.zip, $kb KB). Tap to open.",
              destination = sourceDest,
            )
          }

          ACTION_SHARE_REPO_ZIP -> {
            val branch = intent.getStringExtra(EXTRA_BRANCH).orEmpty()
            val file = repoStore.exportRepoZipToShareFile(owner, repo, branch) { pct, stage ->
              emitProgress(transferId, pct, stage)
            }.getOrThrow()
            val sizeText = ApkInstallerHelper.formatBytes(file.length())
            finishTransfer(
              id = transferId,
              success = true,
              title = "ZIP Ready to Share (100%)",
              message = "Prepared ${file.name} ($sizeText). Tap to share archive.",
              destination = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = 0),
              shareFilePath = file.absolutePath,
            )
          }

          ACTION_EXPORT_PORTFOLIO_JSON -> {
            val destUri = extractUri(intent) ?: throw IllegalStateException("Missing JSON URI.")
            val res = repoStore.exportPortfolioBackup(destUri) { pct, stage ->
              emitProgress(transferId, pct, stage)
            }
            val count = res.getOrThrow()
            finishTransfer(
              id = transferId,
              success = true,
              title = "Backup Complete (100%)",
              message = "Exported $count repositories to JSON. Tap to view.",
              destination = TransferDestination(targetTab = 1),
            )
          }

          ACTION_IMPORT_PORTFOLIO_JSON -> {
            val srcUri = extractUri(intent) ?: throw IllegalStateException("Missing JSON URI.")
            val res = repoStore.importPortfolioBackup(srcUri) { pct, stage ->
              emitProgress(transferId, pct, stage)
            }
            val count = res.getOrThrow()
            finishTransfer(
              id = transferId,
              success = true,
              title = "Restore Complete (100%)",
              message = "Restored portfolio ($count entries). Tap to view.",
              destination = TransferDestination(targetTab = 1),
            )
          }

          ACTION_DOWNLOAD_ARTIFACT_APK -> {
            val artifact = ArtifactDto(
              id = intent.getLongExtra(EXTRA_ARTIFACT_ID, 0L),
              name = intent.getStringExtra(EXTRA_ARTIFACT_NAME).orEmpty().ifBlank { "app-debug.apk" },
              sizeInBytes = intent.getLongExtra(EXTRA_ARTIFACT_SIZE, 0L),
              archiveDownloadUrl = intent.getStringExtra(EXTRA_ARTIFACT_URL).orEmpty(),
              expired = false,
              workflowRun = intent.getLongExtra(EXTRA_RUN_ID, -1L).takeIf { it > 0L }?.let { runId ->
                ArtifactWorkflowRunDto(id = runId)
              },
            )
            val apkFile = ecoStore.downloadAndExtractApkFromArtifact(
              owner = owner,
              repo = repo,
              artifact = artifact,
              onProgress = { pct, stage -> emitProgress(transferId, pct, stage) },
            ).getOrThrow()
            AndroidApkMetadataReader.inspectApkFile(applicationContext, apkFile)
            val detailTab = intent.getIntExtra(EXTRA_SRC_DETAIL_TAB, 4)
            finishTransfer(
              id = transferId,
              success = true,
              title = "APK Ready to Install • $repo",
              message = "${apkFile.name} (${ApkInstallerHelper.formatBytes(apkFile.length())}) • Tap Install or open $owner/$repo.",
              destination = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = detailTab),
              apkFilePath = apkFile.absolutePath,
            )
          }

          ACTION_DOWNLOAD_RELEASE_APK -> {
            val asset = ReleaseAssetDto(
              id = intent.getLongExtra(EXTRA_ASSET_ID, 0L),
              name = intent.getStringExtra(EXTRA_ASSET_NAME).orEmpty().ifBlank { "release.apk" },
              size = intent.getLongExtra(EXTRA_ASSET_SIZE, 0L),
              url = intent.getStringExtra(EXTRA_ASSET_URL).orEmpty(),
              browserDownloadUrl = intent.getStringExtra(EXTRA_ASSET_BROWSER_URL).orEmpty(),
            )
            val apkFile = ecoStore.downloadReleaseAssetApk(
              owner = owner,
              repo = repo,
              asset = asset,
              onProgress = { pct, stage -> emitProgress(transferId, pct, stage) },
            ).getOrThrow()
            AndroidApkMetadataReader.inspectApkFile(applicationContext, apkFile)
            val detailTab = intent.getIntExtra(EXTRA_SRC_DETAIL_TAB, 5)
            finishTransfer(
              id = transferId,
              success = true,
              title = "APK Ready to Install • $repo",
              message = "${apkFile.name} (${ApkInstallerHelper.formatBytes(apkFile.length())}) • Tap Install or open Releases.",
              destination = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = detailTab),
              apkFilePath = apkFile.absolutePath,
            )
          }

          ACTION_SAVE_LOCAL_APK -> {
            val destUri = extractUri(intent) ?: throw IllegalStateException("Missing destination URI.")
            val sourcePath = intent.getStringExtra(EXTRA_APK_FILE_PATH).orEmpty()
            val sourceFile = File(sourcePath)
            emitProgress(transferId, 35, "Saving ${sourceFile.name} to storage...")
            val bytes = ApkInstallerHelper.copyFileToUri(applicationContext, sourceFile, destUri).getOrThrow()
            finishTransfer(
              id = transferId,
              success = true,
              title = "APK Saved (100%)",
              message = "Saved ${sourceFile.name} (${ApkInstallerHelper.formatBytes(bytes)}) to device storage.",
              destination = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = 4),
              apkFilePath = sourceFile.absolutePath,
            )
          }

          ACTION_SAVE_REPO_OFFLINE -> {
            val branch = intent.getStringExtra(EXTRA_BRANCH).orEmpty().ifBlank { "main" }
            val count = repoStore.saveRepositoryForOffline(owner, repo, branch) { pct, stage ->
              emitProgress(transferId, pct, stage)
            }.getOrThrow()
            finishTransfer(
              id = transferId,
              success = true,
              title = "Offline Cache Ready (100%)",
              message = "Cached $owner/$repo ($count source files) for offline browsing.",
              destination = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = 0),
            )
          }

          ACTION_ONE_TAP_BUILD_AND_INSTALL -> {
            val branch = intent.getStringExtra(EXTRA_BRANCH).orEmpty().ifBlank { "main" }
            val dest = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = 4)

            emitProgress(transferId, 6, "Checking APK build workflow for $repo...")
            var workflows = ecoStore.fetchWorkflows(owner, repo).getOrDefault(emptyList())
            var apkWorkflows = ApkBuildFilterHelper.filterApkWorkflows(workflows)
            var targetWorkflow = apkWorkflows.firstOrNull { it.path.contains("build-apk", ignoreCase = true) }
              ?: apkWorkflows.firstOrNull {
                it.name.contains("apk", ignoreCase = true) ||
                  it.name.contains("android", ignoreCase = true) ||
                  it.name.contains("build", ignoreCase = true)
              }
              ?: apkWorkflows.firstOrNull()

            var dispatchedWorkflowId: Long? = null
            if (targetWorkflow != null) {
              emitProgress(transferId, 10, "Starting '${targetWorkflow.name}' on '$branch'...")
              val triggerRes = ecoStore.triggerApkBuildWorkflow(owner, repo, targetWorkflow.id, branch)
              if (triggerRes.isSuccess) {
                dispatchedWorkflowId = targetWorkflow.id
              } else {
                val msg = triggerRes.exceptionOrNull()?.message.orEmpty()
                if (!msg.contains("workflow_dispatch", ignoreCase = true) && !msg.contains("404")) {
                  throw triggerRes.exceptionOrNull() ?: IllegalStateException("Could not trigger APK build")
                }
                targetWorkflow = null
              }
            }

            if (targetWorkflow == null) {
              emitProgress(transferId, 8, "Adding fast APK build workflow to $repo ($branch)...")
              ecoStore.installApkBuildWorkflow(owner, repo, branch).getOrThrow()
              for (attempt in 0..4) {
                delay(if (attempt == 0) 650L else 1000L)
                workflows = ecoStore.fetchWorkflows(owner, repo).getOrDefault(emptyList())
                apkWorkflows = ApkBuildFilterHelper.filterApkWorkflows(workflows)
                val found = apkWorkflows.firstOrNull { wf ->
                  wf.path.contains("build-apk", ignoreCase = true) || wf.name.contains("apk", ignoreCase = true)
                } ?: apkWorkflows.firstOrNull()
                if (found != null) {
                  targetWorkflow = found
                  break
                }
              }
              val readyWf = targetWorkflow
              if (readyWf != null) {
                emitProgress(transferId, 11, "Triggering '${readyWf.name}' on '$branch'...")
                var dispatched = ecoStore.triggerApkBuildWorkflow(owner, repo, readyWf.id, branch)
                if (dispatched.isFailure) {
                  delay(750L)
                  dispatched = ecoStore.triggerApkBuildWorkflow(owner, repo, readyWf.id, branch)
                }
                dispatched.getOrThrow()
                dispatchedWorkflowId = readyWf.id
              } else {
                finishTransfer(
                  id = transferId,
                  success = false,
                  title = "Workflow Added ($repo)",
                  message = "Added build-apk.yml on '$branch', still indexing on GitHub. Tap Build again in a few seconds.",
                  destination = dest,
                )
                return@launch
              }
            }

            monitorAndDownloadApk(
              transferId = transferId,
              owner = owner,
              repo = repo,
              ecoStore = ecoStore,
              targetWorkflowId = dispatchedWorkflowId,
              initialGracePolls = 10,
            )
          }

          ACTION_MONITOR_APK_BUILD -> {
            val remainingGracePolls = intent.getIntExtra(EXTRA_GRACE_POLLS, 6)
            val targetWorkflowId = intent.getLongExtra(EXTRA_WORKFLOW_ID, -1L).takeIf { it > 0L }
            monitorAndDownloadApk(
              transferId = transferId,
              owner = owner,
              repo = repo,
              ecoStore = ecoStore,
              targetWorkflowId = targetWorkflowId,
              initialGracePolls = remainingGracePolls,
            )
          }

          ACTION_WEB_DEPLOY_EXISTING -> {
            val branch = intent.getStringExtra(EXTRA_BRANCH).orEmpty().ifBlank { "main" }
            val path = intent.getStringExtra(EXTRA_PAGES_PATH).orEmpty().ifBlank { "/" }
            val makePublicFirst = intent.getBooleanExtra(EXTRA_MAKE_PUBLIC_FIRST, false)

            if (makePublicFirst) {
              emitProgress(transferId, 20, "Making $owner/$repo public...")
              repoStore.makeRepositoryPublic(owner, repo).getOrThrow()
            }
            emitProgress(transferId, 60, "Enabling GitHub Pages on $owner/$repo...")
            val pages = ecoStore.enableOrUpdateGitHubPages(owner, repo, branch, path).getOrThrow()
            val liveUrl = pages.htmlUrl?.ifBlank { null }
              ?: pages.url.ifBlank { ecoStore.buildExpectedPagesUrl(owner, repo) }
            finishTransfer(
              id = transferId,
              success = true,
              title = "Website Published (100%)",
              message = "Live at $liveUrl",
              destination = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = 0),
              deployedUrl = liveUrl,
              deployedPages = pages,
            )
          }

          ACTION_WEB_DEPLOY_ZIP -> {
            val zipUri = extractUri(intent) ?: throw IllegalStateException("Missing website ZIP URI.")
            val repoName = intent.getStringExtra(EXTRA_REPO_NAME).orEmpty()
            val desc = intent.getStringExtra(EXTRA_DESC).orEmpty()
            val branch = intent.getStringExtra(EXTRA_BRANCH).orEmpty().ifBlank { "main" }

            val (entity, count) = repoStore.importZipToNewRepository(
              zipUri = zipUri,
              repoName = repoName,
              description = desc.ifBlank { "Website deployed via GitHub Pro" },
              isPrivate = false,
              commitMessage = "Deploy static website via GitHub Pro",
              addNoJekyll = true,
              onProgress = { pct, stage ->
                emitProgress(transferId, pct.coerceIn(5, 85), stage)
              },
            ).getOrThrow()

            emitProgress(transferId, 92, "Activating GitHub Pages...")
            val pages = ecoStore.enableOrUpdateGitHubPages(
              owner = entity.ownerLogin,
              repo = entity.name,
              branch = entity.defaultBranch.ifBlank { branch },
              path = "/",
            ).getOrThrow()
            val liveUrl = pages.htmlUrl?.ifBlank { null }
              ?: pages.url.ifBlank { ecoStore.buildExpectedPagesUrl(entity.ownerLogin, entity.name) }
            finishTransfer(
              id = transferId,
              success = true,
              title = "Website Deployed (100%)",
              message = "Uploaded $count files • Live at $liveUrl",
              destination = TransferDestination(targetTab = 0, owner = entity.ownerLogin, repo = entity.name, detailTab = 0),
              deployedUrl = liveUrl,
              deployedPages = pages,
            )
          }

          ACTION_WEB_DEPLOY_HTML -> {
            val existingOwner = intent.getStringExtra(EXTRA_OWNER).orEmpty().trim()
            val existingRepo = intent.getStringExtra(EXTRA_REPO).orEmpty().trim()
            val newRepoName = intent.getStringExtra(EXTRA_REPO_NAME).orEmpty().trim().replace(" ", "-")
            var targetBranch = intent.getStringExtra(EXTRA_BRANCH).orEmpty().ifBlank { "main" }
            val cleanFileName = intent.getStringExtra(EXTRA_HTML_FILE_NAME).orEmpty().trim().trimStart('/').ifBlank { "index.html" }
            val htmlFilePath = intent.getStringExtra(EXTRA_HTML_FILE_PATH).orEmpty()
            val htmlContent = File(htmlFilePath).let { f ->
              try {
                if (!f.exists()) throw IllegalStateException("HTML payload file missing.")
                f.readText(Charsets.UTF_8)
              } finally {
                f.delete()
              }
            }

            var targetOwner = existingOwner
            var targetRepo = existingRepo
            var isNewlyCreatedRepo = false

            if (targetOwner.isBlank() || targetRepo.isBlank()) {
              require(newRepoName.isNotBlank()) { "Select a repo or enter a new public repo name." }
              emitProgress(transferId, 20, "Creating public repository $newRepoName...")
              val created = repoStore.createRepository(
                name = newRepoName,
                description = "HTML page deployed with GitHub Pro",
                isPrivate = false,
                autoInit = true,
                gitignoreTemplate = null,
                licenseTemplate = null,
              ).getOrThrow()
              targetOwner = created.ownerLogin
              targetRepo = created.name
              targetBranch = created.defaultBranch.ifBlank { "main" }
              isNewlyCreatedRepo = true
              delay(500L)
            }

            emitProgress(transferId, 52, "Committing $cleanFileName to $targetOwner/$targetRepo...")
            val existingSha = repoStore.fetchFileText(targetOwner, targetRepo, cleanFileName, targetBranch)
              .getOrNull()?.first?.sha
            var commitRes = repoStore.commitFileChange(
              owner = targetOwner,
              repo = targetRepo,
              path = cleanFileName,
              contentText = htmlContent,
              commitMessage = "Deploy $cleanFileName via GitHub Pro",
              existingSha = existingSha,
              branch = targetBranch,
            )
            if (commitRes.isFailure && isNewlyCreatedRepo) {
              delay(800L)
              val retrySha = repoStore.fetchFileText(targetOwner, targetRepo, cleanFileName, targetBranch)
                .getOrNull()?.first?.sha
              commitRes = repoStore.commitFileChange(
                owner = targetOwner,
                repo = targetRepo,
                path = cleanFileName,
                contentText = htmlContent,
                commitMessage = "Deploy $cleanFileName via GitHub Pro",
                existingSha = retrySha,
                branch = targetBranch,
              )
            }
            commitRes.getOrThrow()

            emitProgress(transferId, 84, "Activating GitHub Pages URL...")
            val pages = ecoStore.enableOrUpdateGitHubPages(
              owner = targetOwner,
              repo = targetRepo,
              branch = targetBranch,
              path = "/",
            ).getOrThrow()
            val expectedUrl = ecoStore.buildExpectedPagesUrl(targetOwner, targetRepo, cleanFileName)
            val liveUrl = if (cleanFileName.equals("index.html", ignoreCase = true)) {
              pages.htmlUrl?.ifBlank { null } ?: expectedUrl
            } else {
              expectedUrl
            }
            finishTransfer(
              id = transferId,
              success = true,
              title = "HTML Site Published (100%)",
              message = "Deployed $cleanFileName • $liveUrl",
              destination = TransferDestination(targetTab = 0, owner = targetOwner, repo = targetRepo, detailTab = 0),
              deployedUrl = liveUrl,
              deployedPages = pages,
            )
          }
        }
      } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) {
          activeRunningTransfers.remove(transferId)
          activeJobs.remove(transferId)
          refreshForegroundOrStop()
          return@launch
        }
        finishTransfer(
          id = transferId,
          success = false,
          title = "${initialStatus.title} Failed",
          message = t.message ?: "Background operation interrupted",
          destination = sourceDest,
        )
      } finally {
        activeJobs.remove(transferId)
        stopSelfIfIdle()
      }
    }

    activeJobs[transferId] = job
    return START_NOT_STICKY
  }

  private suspend fun monitorAndDownloadApk(
    transferId: String,
    owner: String,
    repo: String,
    ecoStore: GitHubEcosystemRepository,
    targetWorkflowId: Long?,
    initialGracePolls: Int,
  ) {
    var remainingGracePolls = initialGracePolls
    var totalPolls = 0
    var trackedRunId: Long? = null
    var latestRunId: Long? = null
    var latestRunConclusion: String? = null
    var latestRunNumber = 0
    var finalRuns = emptyList<WorkflowRunDto>()
    var finalArtifacts = emptyList<ArtifactDto>()
    var finalGrouped = emptyMap<Long, List<ArtifactDto>>()
    var finalHeadRun: WorkflowRunDto? = null

    while (coroutineContext.isActive && totalPolls < 240) {
      delay(if (totalPolls == 0) 1000L else 2200L)
      totalPolls++
      val runs = ecoStore.fetchWorkflowRuns(owner, repo).getOrDefault(emptyList())
      finalRuns = runs

      val apkRuns = runs.filter { ApkBuildFilterHelper.isApkBuildWorkflowRun(it, targetWorkflowId) }
        .ifEmpty { runs.filterNot { ApkBuildFilterHelper.isPagesWorkflowRun(it) } }

      val activeRun = trackedRunId?.let { id ->
        apkRuns.firstOrNull {
          it.id == id && (it.status == "queued" || it.status == "in_progress" || it.status == "waiting" || it.status == "requested")
        }
      } ?: apkRuns.firstOrNull {
        it.status == "queued" || it.status == "in_progress" || it.status == "waiting" || it.status == "requested"
      }

      if (activeRun != null && trackedRunId == null) {
        trackedRunId = activeRun.id
      }

      val headRun = activeRun
        ?: trackedRunId?.let { id -> apkRuns.firstOrNull { it.id == id } }
        ?: apkRuns.firstOrNull()
      finalHeadRun = headRun
      if (headRun != null) {
        latestRunId = headRun.id
        latestRunNumber = headRun.runNumber
        latestRunConclusion = headRun.conclusion
      }

      val shouldFetchArtifacts = activeRun == null || totalPolls == 1
      val artifacts = if (shouldFetchArtifacts) {
        ecoStore.fetchRepoArtifacts(owner, repo).getOrDefault(finalArtifacts)
      } else {
        finalArtifacts
      }
      val apkArtifacts = artifacts.filter { ApkBuildFilterHelper.isApkArtifact(it, runs) }
      val grouped = apkArtifacts.filter { it.workflowRun != null }.groupBy { it.workflowRun!!.id }
      finalArtifacts = artifacts
      finalGrouped = grouped

      val headArtifact = headRun?.let { grouped[it.id]?.firstOrNull() } ?: apkArtifacts.firstOrNull()
      val telemetry = if (activeRun != null && activeRun.status == "in_progress") {
        ecoStore.fetchLiveBuildTelemetry(
          owner = owner,
          repo = repo,
          run = activeRun,
          matchedArtifact = headArtifact,
        ).getOrNull()
      } else if (activeRun == null && headRun != null && remainingGracePolls == 0) {
        ecoStore.fetchLiveBuildTelemetry(
          owner = owner,
          repo = repo,
          run = headRun,
          matchedArtifact = headArtifact,
        ).getOrNull()
      } else {
        null
      }

      TransferProgressBus.emitActionsSnapshot(
        ActionsPollSnapshot(
          owner = owner,
          repo = repo,
          runs = runs,
          artifacts = artifacts,
          runArtifactsMap = grouped,
          latestTelemetry = telemetry,
        )
      )

      if (activeRun != null) {
        remainingGracePolls = 0
        val estPct = telemetry?.progressPercent ?: when (activeRun.status) {
          "queued", "waiting", "requested" -> (12 + (totalPolls * 2)).coerceIn(12, 28)
          "in_progress" -> (30 + (totalPolls * 3)).coerceIn(30, 78)
          else -> 50
        }
        val durationSuffix = telemetry?.durationText?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        val label = (telemetry?.headlineText?.takeIf { it.isNotBlank() }
          ?: when (activeRun.status) {
            "queued", "waiting", "requested" -> "Build #${activeRun.runNumber} queued on GitHub Actions..."
            else -> "Compiling APK (#${activeRun.runNumber}) in cloud..."
          }) + durationSuffix
        emitProgress(transferId, estPct.coerceAtMost(79), label)
      } else if (remainingGracePolls > 0) {
        remainingGracePolls--
        emitProgress(transferId, 12, "Waiting for workflow runner to start...")
      } else {
        break
      }
    }

    var resolvedApkArtifact: ArtifactDto? = null
    var runArts: List<ArtifactDto> = emptyList()
    if (latestRunId != null) {
      for (attempt in 0..2) {
        runArts = ecoStore.fetchRunArtifacts(owner, repo, latestRunId)
          .getOrDefault(emptyList())
          .filter { ApkBuildFilterHelper.isApkArtifact(it, finalRuns) }
        if (runArts.isNotEmpty() || !latestRunConclusion.equals("success", ignoreCase = true)) break
        delay(550L)
      }
      val headArt = finalGrouped[latestRunId]?.firstOrNull()
        ?: finalArtifacts.firstOrNull { ApkBuildFilterHelper.isApkArtifact(it, finalRuns) && it.workflowRun?.id == latestRunId }
      resolvedApkArtifact = runArts.firstOrNull() ?: headArt
      TransferProgressBus.emitActionsSnapshot(
        ActionsPollSnapshot(
          owner = owner,
          repo = repo,
          runs = finalRuns,
          artifacts = finalArtifacts,
          runArtifactsMap = finalGrouped + if (runArts.isNotEmpty()) mapOf(latestRunId to runArts) else emptyMap(),
        )
      )
    }

    val dest = TransferDestination(targetTab = 0, owner = owner, repo = repo, detailTab = 4)
    val isCancelled = latestRunConclusion.equals("cancelled", ignoreCase = true)
    val succeeded = latestRunConclusion.equals("success", ignoreCase = true) ||
      (latestRunConclusion == null && resolvedApkArtifact != null)

    if (isCancelled) {
      finishTransfer(
        id = transferId,
        success = false,
        title = "Build Cancelled ($repo)",
        message = "Build #$latestRunNumber was cancelled on $owner/$repo.",
        destination = dest,
      )
    } else if (succeeded) {
      val artifactToDownload = resolvedApkArtifact
      if (artifactToDownload != null) {
        emitProgress(transferId, 80, "Build complete — downloading ${artifactToDownload.name} silently...")
        val downloadRes = ecoStore.downloadAndExtractApkFromArtifact(
          owner = owner,
          repo = repo,
          artifact = artifactToDownload,
          onProgress = { dlPct, stage ->
            val mappedPct = (80 + (dlPct * 20) / 100).coerceIn(80, 99)
            emitProgress(transferId, mappedPct, stage)
          },
        )
        val completedTelemetry = finalHeadRun?.let { targetRun ->
          ecoStore.fetchLiveBuildTelemetry(
            owner = owner,
            repo = repo,
            run = targetRun,
            matchedArtifact = artifactToDownload,
          ).getOrNull()
        }
        if (completedTelemetry != null) {
          TransferProgressBus.emitActionsSnapshot(
            ActionsPollSnapshot(
              owner = owner,
              repo = repo,
              runs = finalRuns,
              artifacts = finalArtifacts,
              runArtifactsMap = finalGrouped + if (runArts.isNotEmpty() && latestRunId != null) mapOf(latestRunId to runArts) else emptyMap(),
              latestTelemetry = completedTelemetry,
            )
          )
        }
        val downloadedFile = downloadRes.getOrNull()
        if (downloadedFile != null && downloadedFile.exists()) {
          AndroidApkMetadataReader.inspectApkFile(applicationContext, downloadedFile)
          finishTransfer(
            id = transferId,
            success = true,
            title = "APK Ready to Install • $repo",
            message = "${downloadedFile.name} (${ApkInstallerHelper.formatBytes(downloadedFile.length())}) • Tap Install or open $owner/$repo.",
            destination = dest,
            apkFilePath = downloadedFile.absolutePath,
          )
        } else {
          finishTransfer(
            id = transferId,
            success = true,
            title = "APK Build Ready ($repo)",
            message = "Build #$latestRunNumber finished. Tap to download & install ${artifactToDownload.name}.",
            destination = dest,
          )
        }
      } else {
        finishTransfer(
          id = transferId,
          success = true,
          title = "APK Ready ($repo • 100%)",
          message = "Build #$latestRunNumber finished on $owner/$repo. Tap to download & install APK.",
          destination = dest,
        )
      }
    } else {
      finishTransfer(
        id = transferId,
        success = false,
        title = "APK Build Failed ($repo)",
        message = "Build #$latestRunNumber ended with '${latestRunConclusion ?: "timeout"}'. Tap to inspect live logs.",
        destination = dest,
      )
    }
  }

  private fun resolveActionKind(action: String): TransferActionKind = when (action) {
    ACTION_IMPORT_ZIP_NEW_REPO -> TransferActionKind.IMPORT_ZIP_NEW_REPO
    ACTION_IMPORT_ZIP_EXISTING -> TransferActionKind.IMPORT_ZIP_EXISTING
    ACTION_EXPORT_REPO_ZIP -> TransferActionKind.EXPORT_REPO_ZIP
    ACTION_SHARE_REPO_ZIP -> TransferActionKind.SHARE_REPO_ZIP
    ACTION_EXPORT_PORTFOLIO_JSON -> TransferActionKind.EXPORT_PORTFOLIO_JSON
    ACTION_IMPORT_PORTFOLIO_JSON -> TransferActionKind.IMPORT_PORTFOLIO_JSON
    ACTION_DOWNLOAD_ARTIFACT_APK -> TransferActionKind.DOWNLOAD_ARTIFACT_APK
    ACTION_DOWNLOAD_RELEASE_APK -> TransferActionKind.DOWNLOAD_RELEASE_APK
    ACTION_SAVE_LOCAL_APK -> TransferActionKind.SAVE_LOCAL_APK
    ACTION_MONITOR_APK_BUILD, ACTION_ONE_TAP_BUILD_AND_INSTALL -> TransferActionKind.MONITOR_APK_BUILD
    ACTION_SAVE_REPO_OFFLINE -> TransferActionKind.SAVE_REPO_OFFLINE
    ACTION_WEB_DEPLOY_EXISTING -> TransferActionKind.WEB_DEPLOY_EXISTING
    ACTION_WEB_DEPLOY_ZIP -> TransferActionKind.WEB_DEPLOY_ZIP
    ACTION_WEB_DEPLOY_HTML -> TransferActionKind.WEB_DEPLOY_HTML
    else -> TransferActionKind.GENERIC
  }

  private fun resolveInitialTitle(action: String, intent: Intent, owner: String, repo: String): String = when (action) {
    ACTION_IMPORT_ZIP_NEW_REPO -> "Importing ${intent.getStringExtra(EXTRA_REPO_NAME).orEmpty()}"
    ACTION_IMPORT_ZIP_EXISTING -> "Merging ZIP into $repo"
    ACTION_EXPORT_REPO_ZIP -> "Downloading $repo.zip"
    ACTION_SHARE_REPO_ZIP -> "Preparing $repo.zip to Share"
    ACTION_EXPORT_PORTFOLIO_JSON -> "Exporting Portfolio JSON"
    ACTION_IMPORT_PORTFOLIO_JSON -> "Importing Portfolio JSON"
    ACTION_DOWNLOAD_ARTIFACT_APK -> "Downloading ${intent.getStringExtra(EXTRA_ARTIFACT_NAME).orEmpty().ifBlank { "APK" }}"
    ACTION_DOWNLOAD_RELEASE_APK -> "Downloading ${intent.getStringExtra(EXTRA_ASSET_NAME).orEmpty().ifBlank { "Release APK" }}"
    ACTION_SAVE_LOCAL_APK -> "Saving APK to Storage"
    ACTION_MONITOR_APK_BUILD, ACTION_ONE_TAP_BUILD_AND_INSTALL -> "Building APK ($repo)"
    ACTION_SAVE_REPO_OFFLINE -> "Saving $repo Offline"
    ACTION_WEB_DEPLOY_EXISTING -> "Publishing $repo to Pages"
    ACTION_WEB_DEPLOY_ZIP -> "Deploying ${intent.getStringExtra(EXTRA_REPO_NAME).orEmpty()} Site"
    ACTION_WEB_DEPLOY_HTML -> "Deploying ${intent.getStringExtra(EXTRA_HTML_FILE_NAME).orEmpty().ifBlank { "HTML" }}"
    else -> if (repo.isNotBlank()) "Processing $repo" else "GitHub Pro Background Task"
  }

  private fun resolveInitialStage(action: String): String = when (action) {
    ACTION_MONITOR_APK_BUILD -> "Waiting for GitHub Actions build..."
    ACTION_ONE_TAP_BUILD_AND_INSTALL -> "Preparing fast cloud APK build..."
    ACTION_DOWNLOAD_ARTIFACT_APK, ACTION_DOWNLOAD_RELEASE_APK -> "Connecting to download APK..."
    ACTION_SAVE_REPO_OFFLINE -> "Caching repository for offline access..."
    ACTION_WEB_DEPLOY_EXISTING, ACTION_WEB_DEPLOY_ZIP, ACTION_WEB_DEPLOY_HTML -> "Deploying website to GitHub Pages..."
    else -> "Starting background task..."
  }

  private fun resolveDirection(action: String): TransferDirection = when (action) {
    ACTION_EXPORT_REPO_ZIP,
    ACTION_SHARE_REPO_ZIP,
    ACTION_EXPORT_PORTFOLIO_JSON,
    ACTION_DOWNLOAD_ARTIFACT_APK,
    ACTION_DOWNLOAD_RELEASE_APK,
    ACTION_SAVE_LOCAL_APK,
    ACTION_SAVE_REPO_OFFLINE -> TransferDirection.EXPORT
    else -> TransferDirection.IMPORT
  }

  private fun extractUri(intent: Intent): Uri? {
    intent.data?.let { return it }
    val raw = intent.getStringExtra(EXTRA_URI_STRING)
    return raw?.let { Uri.parse(it) }
  }

  private fun emitProgress(
    transferId: String,
    percent: Int,
    stage: String,
    deployedUrl: String? = null,
  ) {
    TransferProgressBus.updateProgress(transferId, percent, stage, deployedUrl)
    val updated = TransferProgressBus.getById(transferId) ?: return
    if (activeRunningTransfers.containsKey(transferId)) {
      activeRunningTransfers[transferId] = updated
    }
    postOrUpdateProgressNotification()
  }

  private fun perTaskNotifId(transferId: String): Int =
    10_000 + (transferId.hashCode() and 0x7FFF)

  private fun cancelPerTaskNotification(transferId: String) {
    NotificationManagerCompat.from(this).cancel(perTaskNotifId(transferId))
  }

  private fun finishTransfer(
    id: String,
    success: Boolean,
    title: String,
    message: String,
    destination: TransferDestination,
    apkFilePath: String? = null,
    shareFilePath: String? = null,
    deployedUrl: String? = null,
    deployedPages: PagesDto? = null,
  ) {
    val notifId = completionIdSeq.incrementAndGet()
    activeRunningTransfers.remove(id)
    cancelPerTaskNotification(id)
    TransferProgressBus.complete(
      id = id,
      success = success,
      finalMessage = message,
      completionDestination = destination,
      apkFilePath = apkFilePath,
      shareFilePath = shareFilePath,
      deployedUrl = deployedUrl,
      deployedPages = deployedPages,
      completionNotifId = notifId,
    )

    refreshForegroundOrStop()
    postCompletionNotification(
      notifId = notifId,
      title = title,
      message = message,
      destination = destination,
      success = success,
      apkFilePath = apkFilePath,
      shareFilePath = shareFilePath,
      deployedUrl = deployedUrl,
    )
  }

  private fun startOrRefreshForeground(fallbackStatus: ActiveTransferStatus) {
    synchronized(notificationLock) {
      val running = activeRunningTransfers.values.sortedByDescending { it.updatedAtMs }
      val notif = if (running.isEmpty()) {
        buildProgressNotification(listOf(fallbackStatus))
      } else {
        buildProgressNotification(running)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceCompat.startForeground(
          this,
          NOTIFICATION_ID_PROGRESS,
          notif,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
      } else {
        startForeground(NOTIFICATION_ID_PROGRESS, notif)
      }
      postIndividualNotificationsIfMultiple(running)
    }
  }

  private fun postOrUpdateProgressNotification() {
    synchronized(notificationLock) {
      val running = activeRunningTransfers.values.sortedByDescending { it.updatedAtMs }
      if (running.isEmpty()) return
      if (canPostNotifications()) {
        NotificationManagerCompat.from(this)
          .notify(NOTIFICATION_ID_PROGRESS, buildProgressNotification(running))
        postIndividualNotificationsIfMultiple(running)
      }
    }
  }

  private fun postIndividualNotificationsIfMultiple(running: List<ActiveTransferStatus>) {
    if (!canPostNotifications() || running.size <= 1) return
    val mgr = NotificationManagerCompat.from(this)
    running.forEach { task ->
      val taskNotifId = perTaskNotifId(task.id)
      val itemNotif = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
        .setSmallIcon(R.drawable.ic_widget_sync)
        .setContentTitle("${task.title} • ${task.progressPercent}%")
        .setContentText(task.stageDetail)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setGroup(GROUP_KEY_TASKS)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setProgress(100, task.progressPercent, false)
        .setContentIntent(
          createDestinationPendingIntent(
            dest = task.sourceDestination,
            requestCode = taskNotifId,
            isCompletion = false,
            notifId = taskNotifId,
          )
        )
        .build()
      mgr.notify(taskNotifId, itemNotif)
    }
  }

  private fun refreshForegroundOrStop() {
    synchronized(notificationLock) {
      val remaining = activeRunningTransfers.values.sortedByDescending { it.updatedAtMs }
      if (remaining.isNotEmpty()) {
        val notif = buildProgressNotification(remaining)
        if (canPostNotifications()) {
          NotificationManagerCompat.from(this).notify(NOTIFICATION_ID_PROGRESS, notif)
          if (remaining.size == 1) {
            cancelPerTaskNotification(remaining.first().id)
          } else {
            postIndividualNotificationsIfMultiple(remaining)
          }
        }
      } else {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID_PROGRESS)
      }
    }
  }

  private fun stopSelfIfIdle() {
    synchronized(notificationLock) {
      if (activeRunningTransfers.isEmpty() && activeJobs.isEmpty()) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID_PROGRESS)
        stopSelf()
      }
    }
  }

  private fun buildProgressNotification(runningList: List<ActiveTransferStatus>): Notification {
    val lead = runningList.first()
    val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
      .setSmallIcon(R.drawable.ic_widget_sync)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setCategory(NotificationCompat.CATEGORY_PROGRESS)
      .setGroup(GROUP_KEY_TASKS)
      .setContentIntent(
        createDestinationPendingIntent(
          dest = lead.sourceDestination,
          requestCode = 4101,
          isCompletion = false,
          notifId = NOTIFICATION_ID_PROGRESS,
        )
      )

    if (runningList.size == 1) {
      builder
        .setContentTitle("${lead.title} • ${lead.progressPercent}%")
        .setContentText(lead.stageDetail)
        .setProgress(100, lead.progressPercent, false)
    } else {
      val avgPct = (runningList.sumOf { it.progressPercent } / runningList.size).coerceIn(0, 100)
      val inbox = NotificationCompat.InboxStyle()
        .setBigContentTitle("${runningList.size} simultaneous builds/tasks running")
      runningList.take(6).forEach { task ->
        inbox.addLine("${task.title} (${task.progressPercent}%) • ${task.stageDetail}")
      }
      builder
        .setGroupSummary(true)
        .setContentTitle("${runningList.size} active builds/tasks • $avgPct%")
        .setContentText("${lead.title}: ${lead.stageDetail}")
        .setStyle(inbox)
        .setProgress(100, avgPct, false)
    }
    return builder.build()
  }

  private fun postCompletionNotification(
    notifId: Int,
    title: String,
    message: String,
    destination: TransferDestination,
    success: Boolean,
    apkFilePath: String? = null,
    shareFilePath: String? = null,
    deployedUrl: String? = null,
  ) {
    if (!canPostNotifications()) return
    val builder = NotificationCompat.Builder(this, CHANNEL_COMPLETE)
      .setSmallIcon(if (success) R.drawable.ic_widget_add else R.drawable.ic_widget_sync)
      .setContentTitle(title)
      .setContentText(message)
      .setStyle(NotificationCompat.BigTextStyle().bigText(message))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_STATUS)
      .setDefaults(NotificationCompat.DEFAULT_ALL)
      .setAutoCancel(true)
      .setContentIntent(
        createDestinationPendingIntent(
          dest = destination,
          requestCode = notifId,
          isCompletion = true,
          notifId = notifId,
          apkFilePath = apkFilePath,
        )
      )

    if (success && !apkFilePath.isNullOrBlank()) {
      val apkFile = File(apkFilePath)
      if (apkFile.exists()) {
        val installPending = createDestinationPendingIntent(
          dest = destination,
          requestCode = notifId + 30_000,
          isCompletion = true,
          notifId = notifId,
          apkFilePath = apkFilePath,
          installApkNow = true,
        )
        builder.addAction(R.drawable.ic_widget_add, "Install", installPending)
      }
    }

    if (success && !shareFilePath.isNullOrBlank()) {
      runCatching {
        val file = File(shareFilePath)
        if (file.exists()) {
          val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
          val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
          val chooser = Intent.createChooser(shareIntent, "Share Repository ZIP").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
          val sharePending = PendingIntent.getActivity(
            this,
            notifId + 10_000,
            chooser,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          builder.addAction(R.drawable.ic_widget_sync, "Share ZIP", sharePending)
        }
      }
    }

    if (success && !deployedUrl.isNullOrBlank()) {
      runCatching {
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(deployedUrl)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val viewPending = PendingIntent.getActivity(
          this,
          notifId + 20_000,
          viewIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.addAction(R.drawable.ic_widget_add, "Open Site", viewPending)
      }
    }

    NotificationManagerCompat.from(this).notify(notifId, builder.build())
  }

  private fun createDestinationPendingIntent(
    dest: TransferDestination,
    requestCode: Int,
    isCompletion: Boolean,
    notifId: Int,
    apkFilePath: String? = null,
    installApkNow: Boolean = false,
  ): PendingIntent {
    val launchIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
      putExtra(EXTRA_TRANSFER_NAV_TARGET_TAB, dest.targetTab)
      if (!dest.owner.isNullOrBlank() && !dest.repo.isNullOrBlank()) {
        putExtra(EXTRA_TRANSFER_NAV_OWNER, dest.owner)
        putExtra(EXTRA_TRANSFER_NAV_REPO, dest.repo)
        putExtra(EXTRA_TRANSFER_NAV_DETAIL_TAB, dest.detailTab)
      }
      putExtra(EXTRA_TRANSFER_NAV_DISMISS_POPUP, isCompletion)
      putExtra(EXTRA_TRANSFER_NOTIF_ID, notifId)
      if (!apkFilePath.isNullOrBlank()) {
        putExtra(EXTRA_APK_FILE_PATH, apkFilePath)
      }
      if (installApkNow) {
        putExtra(EXTRA_INSTALL_APK_NOW, true)
      }
    }
    return PendingIntent.getActivity(
      this,
      requestCode,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun canPostNotifications(): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED
  }

  private fun ensureNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val progressChannel = NotificationChannel(
        CHANNEL_PROGRESS,
        "Background Tasks Progress",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Shows live progress for downloads, builds, exports, and deployments"
        setShowBadge(false)
      }
      val completeChannel = NotificationChannel(
        CHANNEL_COMPLETE,
        "Task Completed Alerts",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Heads-up pop-up notification when a download, build, or transfer finishes"
        enableVibration(true)
      }
      manager.createNotificationChannel(progressChannel)
      manager.createNotificationChannel(completeChannel)
    }
  }

  companion object {
    const val CHANNEL_PROGRESS = "repopulse_transfer_progress"
    const val CHANNEL_COMPLETE = "repopulse_transfer_complete"
    const val GROUP_KEY_TASKS = "repopulse_tasks_group"
    const val NOTIFICATION_ID_PROGRESS = 4001
    const val NOTIFICATION_ID_COMPLETE = 4002
    const val NOTIFICATION_ID_DOWNLOAD_POPUP = 4005

    private val completionIdSeq = AtomicInteger(NOTIFICATION_ID_COMPLETE)

    const val EXTRA_TRANSFER_NAV_TARGET_TAB = "extra_transfer_nav_target_tab"
    const val EXTRA_TRANSFER_NAV_OWNER = "extra_transfer_nav_owner"
    const val EXTRA_TRANSFER_NAV_REPO = "extra_transfer_nav_repo"
    const val EXTRA_TRANSFER_NAV_DETAIL_TAB = "extra_transfer_nav_detail_tab"
    const val EXTRA_TRANSFER_NAV_DISMISS_POPUP = "extra_transfer_nav_dismiss_popup"
    const val EXTRA_TRANSFER_NOTIF_ID = "extra_transfer_notif_id"
    const val EXTRA_APK_FILE_PATH = "extra_apk_file_path"
    const val EXTRA_INSTALL_APK_NOW = "extra_install_apk_now"

    private const val ACTION_IMPORT_ZIP_NEW_REPO = "com.example.action.IMPORT_ZIP_NEW_REPO"
    private const val ACTION_IMPORT_ZIP_EXISTING = "com.example.action.IMPORT_ZIP_EXISTING"
    private const val ACTION_EXPORT_REPO_ZIP = "com.example.action.EXPORT_REPO_ZIP"
    private const val ACTION_SHARE_REPO_ZIP = "com.example.action.SHARE_REPO_ZIP"
    private const val ACTION_EXPORT_PORTFOLIO_JSON = "com.example.action.EXPORT_PORTFOLIO_JSON"
    private const val ACTION_IMPORT_PORTFOLIO_JSON = "com.example.action.IMPORT_PORTFOLIO_JSON"
    private const val ACTION_DOWNLOAD_ARTIFACT_APK = "com.example.action.DOWNLOAD_ARTIFACT_APK"
    private const val ACTION_DOWNLOAD_RELEASE_APK = "com.example.action.DOWNLOAD_RELEASE_APK"
    private const val ACTION_SAVE_LOCAL_APK = "com.example.action.SAVE_LOCAL_APK"
    private const val ACTION_MONITOR_APK_BUILD = "com.example.action.MONITOR_APK_BUILD"
    private const val ACTION_ONE_TAP_BUILD_AND_INSTALL = "com.example.action.ONE_TAP_BUILD_AND_INSTALL"
    private const val ACTION_STOP_MONITOR_APK_BUILD = "com.example.action.STOP_MONITOR_APK_BUILD"
    private const val ACTION_SAVE_REPO_OFFLINE = "com.example.action.SAVE_REPO_OFFLINE"
    private const val ACTION_WEB_DEPLOY_EXISTING = "com.example.action.WEB_DEPLOY_EXISTING"
    private const val ACTION_WEB_DEPLOY_ZIP = "com.example.action.WEB_DEPLOY_ZIP"
    private const val ACTION_WEB_DEPLOY_HTML = "com.example.action.WEB_DEPLOY_HTML"

    private const val EXTRA_TRANSFER_ID = "extra_transfer_id"
    private const val EXTRA_ACTION_KEY = "extra_action_key"
    private const val EXTRA_URI_STRING = "extra_uri_string"
    private const val EXTRA_REPO_NAME = "extra_repo_name"
    private const val EXTRA_DESC = "extra_desc"
    private const val EXTRA_IS_PRIVATE = "extra_is_private"
    private const val EXTRA_COMMIT_MSG = "extra_commit_msg"
    private const val EXTRA_OWNER = "extra_owner"
    private const val EXTRA_REPO = "extra_repo"
    private const val EXTRA_BRANCH = "extra_branch"
    private const val EXTRA_SRC_TAB = "extra_src_tab"
    private const val EXTRA_SRC_DETAIL_TAB = "extra_src_detail_tab"

    private const val EXTRA_ARTIFACT_ID = "extra_artifact_id"
    private const val EXTRA_ARTIFACT_NAME = "extra_artifact_name"
    private const val EXTRA_ARTIFACT_URL = "extra_artifact_url"
    private const val EXTRA_ARTIFACT_SIZE = "extra_artifact_size"
    private const val EXTRA_RUN_ID = "extra_run_id"
    private const val EXTRA_ASSET_ID = "extra_asset_id"
    private const val EXTRA_ASSET_NAME = "extra_asset_name"
    private const val EXTRA_ASSET_URL = "extra_asset_url"
    private const val EXTRA_ASSET_BROWSER_URL = "extra_asset_browser_url"
    private const val EXTRA_ASSET_SIZE = "extra_asset_size"
    private const val EXTRA_GRACE_POLLS = "extra_grace_polls"
    private const val EXTRA_PAGES_PATH = "extra_pages_path"
    private const val EXTRA_MAKE_PUBLIC_FIRST = "extra_make_public_first"
    private const val EXTRA_HTML_FILE_NAME = "extra_html_file_name"
    private const val EXTRA_HTML_FILE_PATH = "extra_html_file_path"
    private const val EXTRA_WORKFLOW_ID = "extra_workflow_id"

    fun monitorActionKey(owner: String, repo: String, workflowId: Long? = null): String =
      if (workflowId != null) "monitor:$owner/$repo:$workflowId" else "monitor:$owner/$repo"

    fun startOneTapBuildAndInstall(
      context: Context,
      owner: String,
      repo: String,
      branch: String,
    ): String {
      val prefix = "monitor:$owner/$repo"
      TransferProgressBus.activeTransfers.value.lastOrNull {
        it.isRunning && it.actionKind == TransferActionKind.MONITOR_APK_BUILD && it.actionKey.startsWith(prefix)
      }?.let { return it.id }

      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_ONE_TAP_BUILD_AND_INSTALL
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_ACTION_KEY, prefix)
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_BRANCH, branch.ifBlank { "main" })
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 4)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startMonitorApkBuild(
      context: Context,
      owner: String,
      repo: String,
      gracePolls: Int = 6,
      workflowId: Long? = null,
    ): String {
      val actionKey = monitorActionKey(owner, repo, workflowId)
      TransferProgressBus.findRunningByActionKey(actionKey)?.let { return it.id }
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_MONITOR_APK_BUILD
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_ACTION_KEY, actionKey)
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_GRACE_POLLS, gracePolls)
        if (workflowId != null) putExtra(EXTRA_WORKFLOW_ID, workflowId)
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 4)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun stopMonitorApkBuild(context: Context, owner: String, repo: String, transferId: String? = null) {
      val prefix = "monitor:$owner/$repo"
      val running = if (!transferId.isNullOrBlank()) {
        TransferProgressBus.getById(transferId)
      } else {
        TransferProgressBus.activeTransfers.value.lastOrNull {
          it.isRunning && it.actionKind == TransferActionKind.MONITOR_APK_BUILD && it.actionKey.startsWith(prefix)
        }
      } ?: return
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_STOP_MONITOR_APK_BUILD
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_TRANSFER_ID, running.id)
      }
      runCatching { context.startService(intent) }
    }

    private fun safeStartForeground(context: Context, intent: Intent) {
      runCatching {
        ContextCompat.startForegroundService(context, intent)
      }.onFailure { err ->
        val id = intent.getStringExtra(EXTRA_TRANSFER_ID)
        if (!id.isNullOrBlank()) {
          TransferProgressBus.complete(
            id = id,
            success = false,
            finalMessage = err.message ?: "Could not start background service",
          )
        }
        ErrorDiagnosticsBus.record(
          source = "Background Service",
          summary = err.message ?: "Could not start foreground service",
          details = err.stackTraceToString(),
        )
      }
    }

    fun startImportZipToNewRepo(
      context: Context,
      zipUri: Uri,
      repoName: String,
      description: String,
      isPrivate: Boolean,
      commitMessage: String,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_IMPORT_ZIP_NEW_REPO
        data = zipUri
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_URI_STRING, zipUri.toString())
        putExtra(EXTRA_REPO_NAME, repoName)
        putExtra(EXTRA_DESC, description)
        putExtra(EXTRA_IS_PRIVATE, isPrivate)
        putExtra(EXTRA_COMMIT_MSG, commitMessage)
        putExtra(EXTRA_SRC_TAB, 1)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startImportZipToExistingRepo(
      context: Context,
      zipUri: Uri,
      owner: String,
      repo: String,
      branch: String,
      commitMessage: String,
    ) {
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_IMPORT_ZIP_EXISTING
        data = zipUri
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra(EXTRA_URI_STRING, zipUri.toString())
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_BRANCH, branch)
        putExtra(EXTRA_COMMIT_MSG, commitMessage)
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 1)
      }
      safeStartForeground(context, intent)
    }

    fun startExportRepoZip(
      context: Context,
      owner: String,
      repo: String,
      branch: String,
      destUri: Uri,
      fromDetailScreen: Boolean,
    ) {
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_EXPORT_REPO_ZIP
        data = destUri
        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra(EXTRA_URI_STRING, destUri.toString())
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_BRANCH, branch)
        putExtra(EXTRA_SRC_TAB, if (fromDetailScreen) 0 else 1)
        putExtra(EXTRA_SRC_DETAIL_TAB, 6)
      }
      safeStartForeground(context, intent)
    }

    fun startShareRepoZip(
      context: Context,
      owner: String,
      repo: String,
      branch: String,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_SHARE_REPO_ZIP
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_BRANCH, branch)
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 0)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startExportPortfolioJson(context: Context, destUri: Uri) {
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_EXPORT_PORTFOLIO_JSON
        data = destUri
        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra(EXTRA_URI_STRING, destUri.toString())
        putExtra(EXTRA_SRC_TAB, 1)
      }
      safeStartForeground(context, intent)
    }

    fun startImportPortfolioJson(context: Context, srcUri: Uri) {
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_IMPORT_PORTFOLIO_JSON
        data = srcUri
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra(EXTRA_URI_STRING, srcUri.toString())
        putExtra(EXTRA_SRC_TAB, 1)
      }
      safeStartForeground(context, intent)
    }

    fun startDownloadArtifactApk(
      context: Context,
      owner: String,
      repo: String,
      artifact: ArtifactDto,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_DOWNLOAD_ARTIFACT_APK
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_ACTION_KEY, "art:${artifact.id}")
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_ARTIFACT_ID, artifact.id)
        putExtra(EXTRA_ARTIFACT_NAME, artifact.name)
        putExtra(EXTRA_ARTIFACT_URL, artifact.archiveDownloadUrl)
        putExtra(EXTRA_ARTIFACT_SIZE, artifact.sizeInBytes)
        putExtra(EXTRA_RUN_ID, artifact.workflowRun?.id ?: -1L)
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 4)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startDownloadReleaseApk(
      context: Context,
      owner: String,
      repo: String,
      asset: ReleaseAssetDto,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_DOWNLOAD_RELEASE_APK
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_ACTION_KEY, "rel:${asset.id}")
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_ASSET_ID, asset.id)
        putExtra(EXTRA_ASSET_NAME, asset.name)
        putExtra(EXTRA_ASSET_URL, asset.url)
        putExtra(EXTRA_ASSET_BROWSER_URL, asset.browserDownloadUrl)
        putExtra(EXTRA_ASSET_SIZE, asset.size)
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 5)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startSaveLocalApk(
      context: Context,
      sourceFile: File,
      destUri: Uri,
      owner: String,
      repo: String,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_SAVE_LOCAL_APK
        data = destUri
        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_URI_STRING, destUri.toString())
        putExtra(EXTRA_APK_FILE_PATH, sourceFile.absolutePath)
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 4)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startSaveRepoOffline(
      context: Context,
      owner: String,
      repo: String,
      branch: String,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_SAVE_REPO_OFFLINE
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_ACTION_KEY, "offline:$owner/$repo")
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_BRANCH, branch)
        putExtra(EXTRA_SRC_TAB, 0)
        putExtra(EXTRA_SRC_DETAIL_TAB, 0)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startDeployExistingPages(
      context: Context,
      owner: String,
      repo: String,
      branch: String,
      path: String,
      makePublicFirst: Boolean = false,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_WEB_DEPLOY_EXISTING
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_OWNER, owner)
        putExtra(EXTRA_REPO, repo)
        putExtra(EXTRA_BRANCH, branch)
        putExtra(EXTRA_PAGES_PATH, path)
        putExtra(EXTRA_MAKE_PUBLIC_FIRST, makePublicFirst)
        putExtra(EXTRA_SRC_TAB, 0)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startDeployWebsiteZip(
      context: Context,
      zipUri: Uri,
      repoName: String,
      description: String,
      branch: String,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_WEB_DEPLOY_ZIP
        data = zipUri
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_URI_STRING, zipUri.toString())
        putExtra(EXTRA_REPO_NAME, repoName)
        putExtra(EXTRA_DESC, description)
        putExtra(EXTRA_BRANCH, branch)
        putExtra(EXTRA_SRC_TAB, 1)
      }
      safeStartForeground(context, intent)
      return transferId
    }

    fun startDeployHtmlPages(
      context: Context,
      existingOwner: String?,
      existingRepo: String?,
      newRepoName: String,
      branch: String,
      fileName: String,
      htmlContent: String,
    ): String {
      val transferId = UUID.randomUUID().toString()
      val tmpDir = File(context.cacheDir, "web_deploy_tmp").apply { mkdirs() }
      val payloadFile = File(tmpDir, "html_$transferId.html")
      payloadFile.writeText(htmlContent, Charsets.UTF_8)

      val intent = Intent(context, TransferForegroundService::class.java).apply {
        action = ACTION_WEB_DEPLOY_HTML
        putExtra(EXTRA_TRANSFER_ID, transferId)
        putExtra(EXTRA_OWNER, existingOwner.orEmpty())
        putExtra(EXTRA_REPO, existingRepo.orEmpty())
        putExtra(EXTRA_REPO_NAME, newRepoName)
        putExtra(EXTRA_BRANCH, branch)
        putExtra(EXTRA_HTML_FILE_NAME, fileName)
        putExtra(EXTRA_HTML_FILE_PATH, payloadFile.absolutePath)
        putExtra(EXTRA_SRC_TAB, 0)
      }
      safeStartForeground(context, intent)
      return transferId
    }
  }
}
