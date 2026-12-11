package com.jhdev.github.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.ui.components.AppIdentityEditorDialog
import com.jhdev.github.ui.components.ConfirmDeleteRepoDialog
import com.jhdev.github.ui.components.LanguageDotLabel
import com.jhdev.github.ui.components.VisibilityBadge
import com.jhdev.github.ui.components.rememberNotificationPermissionRunner
import com.jhdev.github.ui.state.RepoDetailViewModel
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.StarGoldColor
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.util.ApkInstallOutcome
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.ErrorDiagnosticsBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoDetailScreen(
  owner: String,
  repoName: String,
  canWrite: Boolean,
  isPinnedToWidget: Boolean,
  directDeleteEnabled: Boolean = false,
  initialDetailTab: Int = 0,
  initialBranch: String? = null,
  initialPath: String? = null,
  initialFilePath: String? = null,
  notificationApkPath: String? = null,
  notificationInstallNow: Boolean = false,
  notificationApkNonce: Long = 0L,
  onConsumeNotificationApk: () -> Unit = {},
  onTogglePinWidget: (String) -> Unit,
  onOpenWebDeploy: (repo: CachedRepoEntity?, initialHtmlMode: Boolean, fileName: String, htmlContent: String) -> Unit = { _, _, _, _ -> },
  onOpenForkedRepo: (owner: String, repo: String) -> Unit = { _, _ -> },
  onNavigateBack: () -> Unit,
  detailViewModel: RepoDetailViewModel = viewModel(),
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val state by detailViewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val requestNotifThen = rememberNotificationPermissionRunner()
  val effectiveCanWrite = canWrite && (state.repo?.canPush == true)

  val tabs = listOf("Overview", "Code", "Commits", "Issues & PRs", "APK & CI", "Releases", "Settings")
  val pagerState = rememberPagerState(initialPage = initialDetailTab.coerceIn(0, tabs.lastIndex)) {
    tabs.size
  }
  var showBranchMenu by remember { mutableStateOf(false) }
  var showCreateBranchDialog by remember { mutableStateOf(false) }
  var branchToDelete by remember { mutableStateOf<String?>(null) }
  var showNewFileDialog by remember { mutableStateOf(false) }
  var showDeleteRepoDialog by remember { mutableStateOf(false) }
  var showIdentityEditor by remember { mutableStateOf(false) }
  var pendingZipUri by remember { mutableStateOf<Uri?>(null) }
  var pendingSaveApkFile by remember { mutableStateOf<File?>(null) }
  var isPullRefreshing by remember { mutableStateOf(false) }

  val isAnyDetailLoading = state.isLoading ||
    state.isBusyAction ||
    state.isLoadingTelemetry ||
    state.isLoadingHooks ||
    state.isLoadingAndroidInfo

  LaunchedEffect(isPullRefreshing, isAnyDetailLoading) {
    if (isPullRefreshing && !isAnyDetailLoading) {
      delay(250)
      isPullRefreshing = false
    }
  }

  LaunchedEffect(owner, repoName, initialBranch, initialPath, initialFilePath) {
    detailViewModel.bindRepository(
      owner = owner,
      repoName = repoName,
      initialBranch = initialBranch,
      initialPath = initialPath,
      initialFilePath = initialFilePath,
    )
  }

  LaunchedEffect(initialDetailTab) {
    val target = initialDetailTab.coerceIn(0, tabs.lastIndex)
    if (pagerState.currentPage != target) {
      pagerState.scrollToPage(target)
    }
  }

  LaunchedEffect(state.deletedSuccessfully) {
    if (state.deletedSuccessfully) {
      onNavigateBack()
    }
  }

  LaunchedEffect(state.statusMessage, state.errorMessage) {
    val err = state.errorMessage
    val status = state.statusMessage
    val fullRepo = state.repo?.fullName ?: "$owner/$repoName"
    if (!err.isNullOrBlank()) {
      val entry = ErrorDiagnosticsBus.record(
        source = "Repository ($fullRepo)",
        summary = err,
        details = err,
        repoFullName = fullRepo,
      )
      detailViewModel.clearMessages()
      val result = snackbarHostState.showSnackbar(
        message = err,
        actionLabel = "Copy Error",
        withDismissAction = true,
        duration = SnackbarDuration.Long,
      )
      if (result == SnackbarResult.ActionPerformed) {
        ErrorDiagnosticsBus.openInspector(entry)
      }
    } else if (!status.isNullOrBlank()) {
      detailViewModel.clearMessages()
      snackbarHostState.showSnackbar(status)
    }
  }

  lateinit var launchInstallApk: (File) -> Unit

  val unknownSourcesLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) {
    val pendingFile = state.pendingInstallApkFile
    if (pendingFile != null && ApkInstallerHelper.canRequestPackageInstalls(context)) {
      launchInstallApk(pendingFile)
    } else if (pendingFile != null) {
      scope.launch {
        snackbarHostState.showSnackbar("Enable 'Allow from this source' in Settings, then tap Install Now.")
      }
    }
  }

  launchInstallApk = { apkFile ->
    when (val outcome = ApkInstallerHelper.launchInstallApk(context, apkFile)) {
      is ApkInstallOutcome.Launched -> {
        detailViewModel.setPendingInstallApk(null)
        scope.launch { snackbarHostState.showSnackbar("Opening installer for ${apkFile.name}") }
      }
      is ApkInstallOutcome.NeedsUnknownSourcesPermission -> {
        detailViewModel.setPendingInstallApk(apkFile)
        unknownSourcesLauncher.launch(outcome.settingsIntent)
      }
      is ApkInstallOutcome.Failed -> {
        val fullRepo = state.repo?.fullName ?: "$owner/$repoName"
        val entry = ErrorDiagnosticsBus.record("APK Installer", outcome.reason, outcome.reason, repoFullName = fullRepo)
        scope.launch {
          val res = snackbarHostState.showSnackbar(
            message = outcome.reason,
            actionLabel = "Copy Error",
            withDismissAction = true,
            duration = SnackbarDuration.Long,
          )
          if (res == SnackbarResult.ActionPerformed) {
            ErrorDiagnosticsBus.openInspector(entry)
          }
        }
      }
    }
  }

  LaunchedEffect(notificationApkNonce, notificationApkPath, notificationInstallNow) {
    val path = notificationApkPath
    if (!path.isNullOrBlank()) {
      val apkFile = File(path)
      if (apkFile.exists()) {
        detailViewModel.setPendingInstallApk(apkFile)
        if (notificationInstallNow) {
          launchInstallApk(apkFile)
        }
      }
      onConsumeNotificationApk()
    }
  }

  val saveApkLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive"),
  ) { uri ->
    val targetFile = pendingSaveApkFile
    pendingSaveApkFile = null
    if (uri != null && targetFile != null) {
      detailViewModel.exportLocalApkToUri(targetFile, uri)
    }
  }

  fun triggerSaveApkToDownloads(apkFile: File) {
    pendingSaveApkFile = apkFile
    val cleanFileName = apkFile.name
      .substringAfter("_art")
      .substringAfter("_rel")
      .substringAfter("_")
      .ifBlank { "app-debug.apk" }
    requestNotifThen {
      saveApkLauncher.launch(if (cleanFileName.endsWith(".apk", ignoreCase = true)) cleanFileName else "$cleanFileName.apk")
    }
  }

  val exportZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    if (uri != null) {
      detailViewModel.exportZipToUri(uri)
    }
  }

  val importZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      pendingZipUri = uri
    }
  }

  fun triggerDownloadZip() {
    requestNotifThen {
      exportZipLauncher.launch("${state.repoName.ifBlank { repoName }}_${state.selectedBranch}.zip")
    }
  }

  fun triggerShareZip() {
    requestNotifThen {
      detailViewModel.shareZipArchive { file ->
        val uri = FileProvider.getUriForFile(
          context,
          "${context.packageName}.fileprovider",
          file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
          type = "application/zip"
          putExtra(Intent.EXTRA_STREAM, uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Repository ZIP"))
      }
    }
  }

  BackHandler {
    if (state.currentPath.isNotEmpty() && pagerState.currentPage == 1) {
      detailViewModel.navigateUpFolder()
    } else {
      onNavigateBack()
    }
  }

  val fullName = state.repo?.fullName ?: "$owner/$repoName"
  val defaultBranchName = state.repo?.defaultBranch ?: "main"

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("detail_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          Column {
            Text(
              text = state.repoName.ifBlank { repoName },
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = fullName,
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        actions = {
          IconButton(onClick = { onTogglePinWidget(fullName) }) {
            Icon(
              imageVector = Icons.Rounded.PushPin,
              contentDescription = "Pin to widget",
              tint = if (isPinnedToWidget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (canWrite) {
            IconButton(onClick = { detailViewModel.toggleStar() }) {
              val starred = state.repo?.isStarred == true
              Icon(
                imageVector = if (starred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                contentDescription = "Toggle star",
                tint = if (starred) StarGoldColor else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = { detailViewModel.refreshAllDetails() }) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh repository")
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      if (state.isLoading || state.isBusyAction) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      }

      if (!state.isOnline) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
              text = if (state.isSavedOffline) "Offline mode — browsing saved repository cache"
              else "Offline mode — showing cached metadata",
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        state.repo?.let { repo ->
          VisibilityBadge(isPrivate = repo.isPrivate)
          if (state.isSavedOffline) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = SyncActiveColor.copy(alpha = 0.16f),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
              ) {
                Icon(Icons.Rounded.CloudDone, contentDescription = "Offline cached", tint = SyncActiveColor, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Offline", style = MaterialTheme.typography.labelSmall, color = SyncActiveColor)
              }
            }
          }
          if (repo.language.isNotBlank()) {
            LanguageDotLabel(language = repo.language)
          }
        }
        Spacer(modifier = Modifier.weight(1f))

        Box {
          AssistChip(
            onClick = { showBranchMenu = true },
            leadingIcon = {
              Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = {
              Text(
                text = state.selectedBranch,
                fontFamily = JetBrainsMonoFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            modifier = Modifier.testTag("branch_selector_chip"),
          )
          DropdownMenu(
            expanded = showBranchMenu,
            onDismissRequest = { showBranchMenu = false },
          ) {
            state.branches.forEach { branch ->
              DropdownMenuItem(
                text = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = branch.name + if (branch.name == defaultBranchName) " (default)" else "",
                      fontFamily = JetBrainsMonoFamily,
                    )
                  }
                },
                onClick = {
                  showBranchMenu = false
                  detailViewModel.selectBranch(branch.name)
                },
              )
            }
            HorizontalDivider()
            DropdownMenuItem(
              leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
              text = { Text("Copy Clone URL") },
              onClick = {
                showBranchMenu = false
                clipboardManager.setText(AnnotatedString("https://github.com/$fullName.git"))
                scope.launch { snackbarHostState.showSnackbar("Copied https://github.com/$fullName.git") }
              },
            )
            if (effectiveCanWrite) {
              DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Create New Branch") },
                onClick = {
                  showBranchMenu = false
                  showCreateBranchDialog = true
                },
              )
              if (state.selectedBranch != defaultBranchName && state.branches.isNotEmpty()) {
                DropdownMenuItem(
                  leadingIcon = {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                  },
                  text = { Text("Delete '${state.selectedBranch}'", color = MaterialTheme.colorScheme.error) },
                  onClick = {
                    showBranchMenu = false
                    branchToDelete = state.selectedBranch
                  },
                )
              }
            }
          }
        }

        IconButton(
          onClick = { triggerDownloadZip() },
          modifier = Modifier
            .size(36.dp)
            .testTag("detail_download_zip_icon"),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = "Download repository ZIP", modifier = Modifier.size(18.dp))
        }

        if (canWrite) {
          IconButton(
            onClick = { detailViewModel.forkCurrentRepository(onOpenForkedRepo) },
            modifier = Modifier
              .size(36.dp)
              .testTag("detail_fork_icon"),
          ) {
            Icon(Icons.Rounded.CallSplit, contentDescription = "Fork repository", modifier = Modifier.size(18.dp))
          }
        }

        IconButton(
          onClick = {
            val html = state.repo?.htmlUrl ?: "https://github.com/$fullName"
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(html)))
          },
          modifier = Modifier.size(36.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open on GitHub", modifier = Modifier.size(18.dp))
        }
      }

      PrimaryScrollableTabRow(
        selectedTabIndex = pagerState.currentPage,
        edgePadding = 12.dp,
      ) {
        tabs.forEachIndexed { index, title ->
          Tab(
            selected = pagerState.currentPage == index,
            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
            text = { Text(title) },
            modifier = Modifier.testTag("repo_tab_${title.lowercase().replace(" ", "_")}"),
          )
        }
      }

      HorizontalPager(
        state = pagerState,
        modifier = Modifier
          .fillMaxSize()
          .testTag("repo_detail_pager"),
      ) { tabIdx ->
        PullToRefreshBox(
          isRefreshing = isPullRefreshing,
          onRefresh = {
            isPullRefreshing = true
            when (tabIdx) {
              4 -> {
                detailViewModel.refreshActionsAndArtifacts()
                detailViewModel.refreshAllDetails()
              }
              6 -> {
                detailViewModel.refreshAllDetails()
                detailViewModel.loadRepoHooks()
              }
              else -> detailViewModel.refreshAllDetails()
            }
          },
          modifier = Modifier.fillMaxSize(),
        ) {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            item {
              when (tabIdx) {
                0 -> RepoOverviewTab(
                  state = state,
                  canWrite = effectiveCanWrite,
                  canFork = canWrite,
                  onOpenCodeTab = { scope.launch { pagerState.animateScrollToPage(1) } },
                  onDownloadZip = { triggerDownloadZip() },
                  onShareZip = { triggerShareZip() },
                  onForkRepo = { detailViewModel.forkCurrentRepository(onOpenForkedRepo) },
                  onSaveOffline = { requestNotifThen { detailViewModel.saveForOffline() } },
                  onOpenWebDeploy = { onOpenWebDeploy(state.repo, false, "index.html", "") },
                  onOpenApkTab = { scope.launch { pagerState.animateScrollToPage(4) } },
                  onBuildAndInstall = {
                    requestNotifThen { detailViewModel.triggerApkBuild(null) }
                  },
                  onInstallApk = { apkFile -> launchInstallApk(apkFile) },
                )
              1 -> RepoCodeTab(
                state = state,
                canEdit = effectiveCanWrite,
                onNavigateFolder = { detailViewModel.navigateToFolder(it) },
                onNavigateUp = { detailViewModel.navigateUpFolder() },
                onOpenFile = { detailViewModel.openFile(it) },
                onNewFileClick = { showNewFileDialog = true },
                onImportZipIntoBranchClick = {
                  importZipLauncher.launch(
                    arrayOf(
                      "application/zip",
                      "application/x-zip-compressed",
                      "multipart/x-zip",
                      "application/octet-stream",
                    )
                  )
                },
              )
              2 -> RepoCommitsTab(
                commits = state.commits,
                isLoadingDiff = state.isLoadingCommitDetail,
                onSelectCommit = { sha -> detailViewModel.openCommitDetail(sha) },
              )
              3 -> RepoIssuesTab(
                issues = state.issues,
                pullRequests = state.pullRequests,
                branches = state.branches,
                defaultBranch = defaultBranchName,
                filterState = state.issueFilterState,
                canEdit = effectiveCanWrite,
                onSelectFilter = { detailViewModel.loadIssues(it) },
                onCreateIssue = { title, body -> detailViewModel.createIssue(title, body) },
                onToggleIssueState = { detailViewModel.toggleIssueState(it) },
                onCreatePullRequest = { title, head, base, body ->
                  detailViewModel.createPullRequest(title, head, base, body)
                },
                onMergePullRequest = { num, method -> detailViewModel.mergePullRequest(num, method) },
              )
              4 -> RepoActionsTab(
                selectedBranch = state.selectedBranch,
                workflows = state.workflows,
                workflowRuns = state.workflowRuns,
                repoArtifacts = state.repoArtifacts,
                runArtifactsMap = state.runArtifactsMap,
                localApkFiles = state.localApkFiles,
                pendingInstallApkFile = state.pendingInstallApkFile,
                localApkDetailsMap = state.localApkDetailsMap,
                activeRepoBuilds = state.activeRepoBuilds,
                liveTelemetry = state.liveTelemetry,
                isLoadingTelemetry = state.isLoadingTelemetry,
                androidProjectInfo = state.androidProjectInfo,
                isLoadingAndroidInfo = state.isLoadingAndroidInfo,
                canEdit = effectiveCanWrite,
                isBusyAction = state.isBusyAction,
                isPollingApkBuild = state.isPollingApkBuild,
                apkWorkflowHasPushTrigger = state.apkWorkflowHasPushTrigger,
                isDownloadingApk = state.isDownloadingApk,
                apkDownloadProgress = state.apkDownloadProgress,
                apkDownloadLabel = state.apkDownloadLabel,
                onSetupAndBuildApk = { triggerNow ->
                  requestNotifThen { detailViewModel.setupApkBuildWorkflowAndTrigger(triggerImmediately = triggerNow) }
                },
                onTriggerApkBuild = { wfId ->
                  requestNotifThen { detailViewModel.triggerApkBuild(wfId) }
                },
                onStopPolling = { transferId -> detailViewModel.stopApkBuildPolling(transferId) },
                onRefreshActions = { detailViewModel.refreshActionsAndArtifacts() },
                onLoadRunArtifacts = { detailViewModel.loadArtifactsForRun(it) },
                onInstallArtifactApk = { artifact ->
                  requestNotifThen {
                    detailViewModel.downloadArtifactApk(artifact) { apkFile ->
                      launchInstallApk(apkFile)
                    }
                  }
                },
                onSaveArtifactApk = { artifact ->
                  requestNotifThen {
                    detailViewModel.downloadArtifactApk(artifact) { apkFile ->
                      triggerSaveApkToDownloads(apkFile)
                    }
                  }
                },
                onInstallLocalApk = { apkFile -> launchInstallApk(apkFile) },
                onSaveLocalApk = { apkFile -> triggerSaveApkToDownloads(apkFile) },
                onRerunWorkflow = { detailViewModel.rerunWorkflow(it) },
                onInspectRunError = { detailViewModel.inspectWorkflowRunError(it) },
                onSelectRunTelemetry = { detailViewModel.selectRunTelemetry(it) },
                onRefreshIdentity = { detailViewModel.loadAndroidProjectIdentity() },
                onOpenIdentityEditor = { showIdentityEditor = true },
              )
              5 -> RepoReleasesTab(
                releases = state.releases,
                canEdit = effectiveCanWrite,
                isDownloadingApk = state.isDownloadingApk,
                onCreateRelease = { tag, title, notes, pre ->
                  detailViewModel.createRelease(tag, title, notes, pre)
                },
                onDeleteRelease = { detailViewModel.deleteRelease(it) },
                onInstallReleaseApk = { asset ->
                  requestNotifThen {
                    detailViewModel.downloadReleaseApk(asset) { apkFile ->
                      launchInstallApk(apkFile)
                    }
                  }
                },
                onSaveReleaseApk = { asset ->
                  requestNotifThen {
                    detailViewModel.downloadReleaseApk(asset) { apkFile ->
                      triggerSaveApkToDownloads(apkFile)
                    }
                  }
                },
              )
              6 -> RepoSettingsTab(
                repo = state.repo,
                canEdit = effectiveCanWrite,
                isBusy = state.isBusyAction,
                onSaveSettings = { newName, desc, home, priv, defBranch, arch, issues, wiki, topics ->
                  detailViewModel.updateRepositorySettings(
                    newName, desc, home, priv, defBranch, arch, issues, wiki, topics
                  )
                },
                onExportZip = { triggerDownloadZip() },
                onShareZip = { triggerShareZip() },
                onRequestDeleteRepo = { showDeleteRepoDialog = true },
                hooks = state.hooks,
                isLoadingHooks = state.isLoadingHooks,
                hooksNotice = state.hooksNotice,
                onLoadHooks = { detailViewModel.loadRepoHooks() },
                onCreateHook = { url, events -> detailViewModel.createRepoHook(url, events) },
                onPingHook = { hookId -> detailViewModel.pingRepoHook(hookId) },
                onDeleteHook = { hookId -> detailViewModel.deleteRepoHook(hookId) },
              )
              }
            }
          }
        }
      }
    }
  }

  state.openFile?.let { fileState ->
    CodeEditorDialog(
      file = fileState,
      branch = state.selectedBranch,
      canEdit = effectiveCanWrite,
      isBusy = state.isBusyAction,
      directDeleteEnabled = directDeleteEnabled,
      onDeployHtml = { htmlFileName, htmlContent ->
        onOpenWebDeploy(state.repo, true, htmlFileName, htmlContent)
      },
      onClose = { detailViewModel.closeOpenFile() },
      onCommit = { content, msg -> detailViewModel.commitOpenFile(content, msg) },
      onDeleteFile = { msg -> detailViewModel.deleteOpenFile(msg) },
    )
  }

  state.selectedCommitDetail?.let { detail ->
    CommitDiffDialog(
      detail = detail,
      onDismiss = { detailViewModel.closeCommitDetail() },
    )
  }

  if (showCreateBranchDialog) {
    var branchName by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showCreateBranchDialog = false },
      title = { Text("Create New Branch") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Branch off '${state.selectedBranch}':", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(
            value = branchName,
            onValueChange = { branchName = it.replace(" ", "-") },
            label = { Text("Branch name") },
            placeholder = { Text("feature/mobile-ui") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showCreateBranchDialog = false
            detailViewModel.createBranch(branchName)
          },
          enabled = branchName.isNotBlank(),
        ) {
          Text("Create Branch")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateBranchDialog = false }) { Text("Cancel") }
      },
    )
  }

  branchToDelete?.let { targetBranch ->
    AlertDialog(
      onDismissRequest = { branchToDelete = null },
      title = { Text("Delete Branch?") },
      text = { Text("Delete remote branch '$targetBranch' from $fullName?") },
      confirmButton = {
        Button(
          onClick = {
            branchToDelete = null
            detailViewModel.deleteBranch(targetBranch)
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) {
          Text("Delete Branch")
        }
      },
      dismissButton = {
        TextButton(onClick = { branchToDelete = null }) { Text("Cancel") }
      },
    )
  }

  if (showNewFileDialog) {
    var fileName by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showNewFileDialog = false },
      title = { Text("Create New File") },
      text = {
        OutlinedTextField(
          value = fileName,
          onValueChange = { fileName = it },
          label = { Text("File path / name") },
          placeholder = { Text("notes.md or src/Main.kt") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("new_file_name_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showNewFileDialog = false
            detailViewModel.openNewFileDraft(fileName)
          },
          enabled = fileName.isNotBlank(),
        ) {
          Text("Open Editor")
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
      },
    )
  }

  pendingZipUri?.let { zipUri ->
    var commitMsg by remember { mutableStateOf("Import ZIP files into ${state.selectedBranch}") }
    AlertDialog(
      onDismissRequest = { pendingZipUri = null },
      title = { Text("Merge ZIP into '${state.selectedBranch}'") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Files inside the selected ZIP archive will be uploaded and committed to $fullName.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = commitMsg,
            onValueChange = { commitMsg = it },
            label = { Text("Commit message") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            pendingZipUri = null
            requestNotifThen {
              detailViewModel.importZipIntoBranch(zipUri, commitMsg)
            }
          },
        ) {
          Text("Import & Commit")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingZipUri = null }) { Text("Cancel") }
      },
    )
  }

  if (showDeleteRepoDialog) {
    ConfirmDeleteRepoDialog(
      fullName = fullName,
      quickConfirmOnly = directDeleteEnabled,
      onDismiss = { showDeleteRepoDialog = false },
      onConfirmDelete = {
        showDeleteRepoDialog = false
        detailViewModel.deleteCurrentRepository()
      },
    )
  }

  if (showIdentityEditor) {
    state.androidProjectInfo?.let { info ->
      AppIdentityEditorDialog(
        projectInfo = info,
        branchName = state.selectedBranch,
        isSaving = state.isCommittingIdentity,
        progressMessage = state.identityCommitProgress,
        onDismiss = { showIdentityEditor = false },
        onApply = { newAppName, newPkg, refactorNs, iconUri, bgArgb, inset, msg, autoBuild ->
          requestNotifThen {
            detailViewModel.applyAndroidIdentityUpdate(
              newAppName = newAppName,
              newApplicationId = newPkg,
              refactorNamespace = refactorNs,
              selectedIconUri = iconUri,
              iconBgArgb = bgArgb,
              addAdaptiveInset = inset,
              commitMessage = msg,
              triggerBuildAfter = autoBuild,
              onDone = { showIdentityEditor = false },
            )
          }
        },
      )
    }
  }
}
