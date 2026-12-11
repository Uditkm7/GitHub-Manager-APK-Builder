package com.jhdev.github.ui.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.BranchDto
import com.jhdev.github.data.remote.CommitDetailResponseDto
import com.jhdev.github.data.remote.CommitListItemDto
import com.jhdev.github.data.remote.IssueDto
import com.jhdev.github.data.remote.PullRequestDto
import com.jhdev.github.data.remote.ReleaseAssetDto
import com.jhdev.github.data.remote.ReleaseDto
import com.jhdev.github.data.remote.RepoContentDto
import com.jhdev.github.data.remote.RepoHookDto
import com.jhdev.github.data.remote.RepoOwnerDto
import com.jhdev.github.data.remote.WorkflowDto
import com.jhdev.github.data.remote.WorkflowRunDto
import com.jhdev.github.data.repository.GitHubAccessRepository
import com.jhdev.github.data.repository.GitHubAndroidProjectRepository
import com.jhdev.github.data.repository.GitHubEcosystemRepository
import com.jhdev.github.data.repository.GitHubRepository
import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.sync.TransferActionKind
import com.jhdev.github.sync.TransferForegroundService
import com.jhdev.github.sync.TransferProgressBus
import com.jhdev.github.util.AndroidApkMetadataReader
import com.jhdev.github.util.AndroidRepoProjectInfo
import com.jhdev.github.util.ApkBuildFilterHelper
import com.jhdev.github.util.ApkDetailedInfo
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.CloudBuildTelemetry
import com.jhdev.github.util.ErrorDiagnosticsBus
import com.jhdev.github.util.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class OpenFileState(
  val path: String,
  val sha: String,
  val content: String,
  val isNewFile: Boolean = false,
)

data class RepoDetailUiState(
  val owner: String = "",
  val repoName: String = "",
  val repo: CachedRepoEntity? = null,
  val selectedBranch: String = "main",
  val branches: List<BranchDto> = emptyList(),
  val currentPath: String = "",
  val files: List<RepoContentDto> = emptyList(),
  val readmeText: String = "",
  val commits: List<CommitListItemDto> = emptyList(),
  val selectedCommitDetail: CommitDetailResponseDto? = null,
  val isLoadingCommitDetail: Boolean = false,
  val issues: List<IssueDto> = emptyList(),
  val issueFilterState: String = "open",
  val pullRequests: List<PullRequestDto> = emptyList(),
  val languages: Map<String, Long> = emptyMap(),
  val collaborators: List<RepoOwnerDto> = emptyList(),
  val workflows: List<WorkflowDto> = emptyList(),
  val workflowRuns: List<WorkflowRunDto> = emptyList(),
  val repoArtifacts: List<ArtifactDto> = emptyList(),
  val runArtifactsMap: Map<Long, List<ArtifactDto>> = emptyMap(),
  val localApkFiles: List<File> = emptyList(),
  val isPollingApkBuild: Boolean = false,
  val apkWorkflowHasPushTrigger: Boolean = false,
  val activeRepoBuilds: List<ActiveTransferStatus> = emptyList(),
  val isDownloadingApk: Boolean = false,
  val apkDownloadProgress: Int = 0,
  val apkDownloadLabel: String = "",
  val pendingInstallApkFile: File? = null,
  val localApkDetailsMap: Map<String, ApkDetailedInfo> = emptyMap(),
  val liveTelemetry: CloudBuildTelemetry? = null,
  val selectedTelemetryRunId: Long? = null,
  val isLoadingTelemetry: Boolean = false,
  val androidProjectInfo: AndroidRepoProjectInfo? = null,
  val isLoadingAndroidInfo: Boolean = false,
  val isCommittingIdentity: Boolean = false,
  val identityCommitProgress: String = "",
  val releases: List<ReleaseDto> = emptyList(),
  val hooks: List<RepoHookDto> = emptyList(),
  val isLoadingHooks: Boolean = false,
  val hooksNotice: String? = null,
  val openFile: OpenFileState? = null,
  val isOnline: Boolean = true,
  val isSavedOffline: Boolean = false,
  val isLoading: Boolean = false,
  val isBusyAction: Boolean = false,
  val activeTransfer: ActiveTransferStatus? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val deletedSuccessfully: Boolean = false,
)

class RepoDetailViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = GitHubRepository.getInstance(application)
  private val ecosystemRepository = GitHubEcosystemRepository(application)
  private val accessRepository = GitHubAccessRepository(application)
  private val androidProjectRepository = GitHubAndroidProjectRepository(application)
  private val networkMonitor = NetworkMonitor.getInstance(application)

  private val _uiState = MutableStateFlow(RepoDetailUiState())
  val uiState: StateFlow<RepoDetailUiState> = _uiState.asStateFlow()

  private var initializedKey: String = ""
  private val handledTransferIds = mutableSetOf<String>()
  private val pendingApkCallbacks = ConcurrentHashMap<String, (File) -> Unit>()
  private val pendingShareCallbacks = ConcurrentHashMap<String, (File) -> Unit>()
  private var observeRepoJob: Job? = null
  private var preferredInitialBranch: String? = null
  private var pendingInitialFilePath: String? = null

  init {
    viewModelScope.launch {
      networkMonitor.isOnline.collect { online ->
        _uiState.update { it.copy(isOnline = online) }
      }
    }
    viewModelScope.launch {
      repository.offlineRepoKeysFlow.collect { keys ->
        val fullName = "${_uiState.value.owner}/${_uiState.value.repoName}"
        if (fullName != "/") {
          _uiState.update { it.copy(isSavedOffline = fullName in keys) }
        }
      }
    }
    viewModelScope.launch {
      TransferProgressBus.actionsUpdates.collect { snapshot ->
        val state = _uiState.value
        if (snapshot.owner == state.owner && snapshot.repo == state.repoName) {
          val incomingTelemetry = snapshot.latestTelemetry?.let { enrichTelemetryWithLocalApks(it, state.localApkDetailsMap) }
          val filteredArtifacts = snapshot.artifacts.filter { ApkBuildFilterHelper.isApkArtifact(it, snapshot.runs) }
          _uiState.update { cur ->
            val shouldUpdateTelemetry = incomingTelemetry != null &&
              (cur.selectedTelemetryRunId == null || cur.selectedTelemetryRunId == incomingTelemetry.runId)
            cur.copy(
              workflowRuns = snapshot.runs,
              repoArtifacts = filteredArtifacts,
              runArtifactsMap = cur.runArtifactsMap + snapshot.runArtifactsMap,
              liveTelemetry = if (shouldUpdateTelemetry) incomingTelemetry else cur.liveTelemetry,
            )
          }
        }
      }
    }
    viewModelScope.launch {
      TransferProgressBus.repoTelemetryMap.collect { telemetryMap ->
        val state = _uiState.value
        val key = "${state.owner}/${state.repoName}"
        val rawTelemetry = telemetryMap[key] ?: return@collect
        if (state.selectedTelemetryRunId == null || state.selectedTelemetryRunId == rawTelemetry.runId) {
          val enriched = enrichTelemetryWithLocalApks(rawTelemetry, state.localApkDetailsMap)
          _uiState.update { it.copy(liveTelemetry = enriched) }
        }
      }
    }
    viewModelScope.launch {
      TransferProgressBus.activeTransfers.collect { transfers ->
        val primary = transfers.lastOrNull { it.isRunning } ?: transfers.lastOrNull()
        val state = _uiState.value
        val owner = state.owner
        val repoName = state.repoName
        val repoBuilds = if (owner.isNotBlank() && repoName.isNotBlank()) {
          transfers.filter {
            it.isRunning &&
              it.actionKind == TransferActionKind.MONITOR_APK_BUILD &&
              it.actionKey.startsWith("monitor:$owner/$repoName")
          }
        } else {
          emptyList()
        }
        _uiState.update {
          it.copy(
            activeTransfer = primary,
            activeRepoBuilds = repoBuilds,
            isPollingApkBuild = repoBuilds.isNotEmpty(),
          )
        }
        if (owner.isBlank() || repoName.isBlank()) return@collect

        val apkTransfer = transfers.lastOrNull {
          (it.actionKind == TransferActionKind.DOWNLOAD_ARTIFACT_APK ||
            it.actionKind == TransferActionKind.DOWNLOAD_RELEASE_APK) &&
            it.sourceDestination.owner == owner &&
            it.sourceDestination.repo == repoName
        }
        if (apkTransfer != null) {
          if (apkTransfer.isRunning) {
            _uiState.update {
              it.copy(
                isDownloadingApk = true,
                apkDownloadProgress = apkTransfer.progressPercent,
                apkDownloadLabel = apkTransfer.stageDetail,
              )
            }
          } else if (handledTransferIds.add(apkTransfer.id)) {
            val callback = pendingApkCallbacks.remove(apkTransfer.id)
            if (apkTransfer.isSuccess == true && !apkTransfer.apkFilePath.isNullOrBlank()) {
              val apkFile = File(apkTransfer.apkFilePath)
              val localApks = ApkInstallerHelper.listLocalApksForRepo(getApplication(), owner, repoName)
              _uiState.update {
                it.copy(
                  isDownloadingApk = false,
                  apkDownloadProgress = 100,
                  apkDownloadLabel = "Ready: ${apkFile.name}",
                  localApkFiles = localApks,
                  pendingInstallApkFile = apkFile,
                  statusMessage = "Downloaded ${apkFile.name}",
                )
              }
              refreshLocalApkDetailsAsync(localApks)
              callback?.invoke(apkFile)
            } else {
              _uiState.update {
                it.copy(
                  isDownloadingApk = false,
                  apkDownloadProgress = 0,
                  apkDownloadLabel = "",
                  errorMessage = apkTransfer.stageDetail,
                )
              }
            }
          }
        }

        val monitorTransfers = transfers.filter {
          it.actionKind == TransferActionKind.MONITOR_APK_BUILD &&
            it.actionKey.startsWith("monitor:$owner/$repoName")
        }
        monitorTransfers.forEach { monitorTransfer ->
          if (!monitorTransfer.isRunning && handledTransferIds.add(monitorTransfer.id)) {
            val localApks = ApkInstallerHelper.listLocalApksForRepo(getApplication(), owner, repoName)
            val autoDownloadedFile = monitorTransfer.apkFilePath?.let { File(it) }?.takeIf { it.exists() }
            _uiState.update {
              it.copy(
                localApkFiles = localApks,
                pendingInstallApkFile = autoDownloadedFile ?: it.pendingInstallApkFile,
                statusMessage = if (monitorTransfer.isSuccess == true) monitorTransfer.stageDetail else it.statusMessage,
                errorMessage = if (monitorTransfer.isSuccess == false) monitorTransfer.stageDetail else it.errorMessage,
              )
            }
            refreshLocalApkDetailsAsync(localApks)
          }
        }

        transfers.forEach { transfer ->
          if (!transfer.isRunning && handledTransferIds.add(transfer.id)) {
            when (transfer.actionKind) {
              TransferActionKind.SHARE_REPO_ZIP -> {
                val cb = pendingShareCallbacks.remove(transfer.id)
                if (transfer.isSuccess == true && !transfer.shareFilePath.isNullOrBlank()) {
                  cb?.invoke(File(transfer.shareFilePath))
                } else if (transfer.isSuccess == false) {
                  _uiState.update { it.copy(errorMessage = transfer.stageDetail) }
                }
              }
              TransferActionKind.SAVE_REPO_OFFLINE -> {
                if (transfer.sourceDestination.owner == owner && transfer.sourceDestination.repo == repoName) {
                  _uiState.update {
                    it.copy(
                      isSavedOffline = if (transfer.isSuccess == true) true else it.isSavedOffline,
                      statusMessage = if (transfer.isSuccess == true) transfer.stageDetail else it.statusMessage,
                      errorMessage = if (transfer.isSuccess == false) transfer.stageDetail else it.errorMessage,
                    )
                  }
                }
              }
              TransferActionKind.SAVE_LOCAL_APK -> {
                if (transfer.sourceDestination.owner == owner && transfer.sourceDestination.repo == repoName) {
                  _uiState.update {
                    it.copy(
                      statusMessage = if (transfer.isSuccess == true) transfer.stageDetail else it.statusMessage,
                      errorMessage = if (transfer.isSuccess == false) transfer.stageDetail else it.errorMessage,
                    )
                  }
                }
              }
              else -> {
                if (
                  transfer.isSuccess == true &&
                  transfer.completionDestination.owner == owner &&
                  transfer.completionDestination.repo == repoName
                ) {
                  loadBranchScopedData(owner, repoName, state.selectedBranch, state.currentPath)
                }
              }
            }
          }
        }
      }
    }
  }

  fun bindRepository(
    owner: String,
    repoName: String,
    initialBranch: String? = null,
    initialPath: String? = null,
    initialFilePath: String? = null,
  ) {
    val cleanBranch = initialBranch?.trim()?.takeIf { it.isNotEmpty() }
    val cleanPath = initialPath?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }
    val cleanFile = initialFilePath?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }
    val bindKey = "$owner/$repoName|${cleanBranch.orEmpty()}|${cleanPath.orEmpty()}|${cleanFile.orEmpty()}"
    if (initializedKey == bindKey) return
    initializedKey = bindKey

    preferredInitialBranch = cleanBranch
    pendingInitialFilePath = cleanFile
    val targetPath = cleanPath ?: cleanFile?.substringBeforeLast('/', "")?.takeIf { it.isNotEmpty() }.orEmpty()

    val currentTransfers = TransferProgressBus.activeTransfers.value
    val activeApkTransfer = currentTransfers.lastOrNull {
      it.isRunning &&
        (it.actionKind == TransferActionKind.DOWNLOAD_ARTIFACT_APK ||
          it.actionKind == TransferActionKind.DOWNLOAD_RELEASE_APK) &&
        it.sourceDestination.owner == owner &&
        it.sourceDestination.repo == repoName
    }
    val repoBuilds = currentTransfers.filter {
      it.isRunning &&
        it.actionKind == TransferActionKind.MONITOR_APK_BUILD &&
        it.actionKey.startsWith("monitor:$owner/$repoName")
    }
    val recentCompletedApk = currentTransfers.lastOrNull {
      !it.isRunning &&
        it.isSuccess == true &&
        (it.actionKind == TransferActionKind.DOWNLOAD_ARTIFACT_APK ||
          it.actionKind == TransferActionKind.DOWNLOAD_RELEASE_APK ||
          it.actionKind == TransferActionKind.MONITOR_APK_BUILD) &&
        it.sourceDestination.owner == owner &&
        it.sourceDestination.repo == repoName &&
        !it.apkFilePath.isNullOrBlank()
    }?.apkFilePath?.let { File(it) }?.takeIf { it.exists() }

    _uiState.update {
      it.copy(
        owner = owner,
        repoName = repoName,
        selectedBranch = cleanBranch ?: it.selectedBranch,
        currentPath = targetPath,
        openFile = if (cleanFile != null) it.openFile else null,
        activeRepoBuilds = repoBuilds,
        isPollingApkBuild = repoBuilds.isNotEmpty(),
        isDownloadingApk = activeApkTransfer != null,
        apkDownloadProgress = activeApkTransfer?.progressPercent ?: 0,
        apkDownloadLabel = activeApkTransfer?.stageDetail.orEmpty(),
        pendingInstallApkFile = recentCompletedApk ?: it.pendingInstallApkFile,
        selectedTelemetryRunId = null,
        liveTelemetry = null,
        androidProjectInfo = null,
        isLoading = true,
        errorMessage = null,
      )
    }

    val roomKey = "$owner/$repoName"
    observeRepoJob?.cancel()
    observeRepoJob = viewModelScope.launch {
      var fetchedFallback = false
      repository.observeRepo(roomKey).collect { entity ->
        if (entity != null) {
          _uiState.update { state ->
            val branch = preferredInitialBranch
              ?: if (state.branches.isEmpty()) entity.defaultBranch else state.selectedBranch
            state.copy(repo = entity, selectedBranch = branch)
          }
        } else if (!fetchedFallback && _uiState.value.repo == null) {
          fetchedFallback = true
          ecosystemRepository.fetchSingleRepo(owner, repoName)
            .onSuccess { remote ->
              _uiState.update { state ->
                val branch = preferredInitialBranch
                  ?: if (state.branches.isEmpty()) remote.defaultBranch else state.selectedBranch
                state.copy(repo = remote, selectedBranch = branch)
              }
            }
            .onFailure { err ->
              _uiState.update { state ->
                state.copy(errorMessage = err.message ?: "Unable to load $owner/$repoName")
              }
            }
        }
      }
    }

    refreshAllDetails(owner, repoName)
  }

  fun refreshAllDetails(
    owner: String = _uiState.value.owner,
    repoName: String = _uiState.value.repoName,
  ) {
    if (owner.isBlank() || repoName.isBlank()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }

      val branchesRes = repository.fetchBranches(owner, repoName)
      val branches = branchesRes.getOrDefault(emptyList())
      val requestedBranch = preferredInitialBranch
      val activeBranch = requestedBranch
        ?.takeIf { branchName -> branches.isEmpty() || branches.any { it.name == branchName } }
        ?: _uiState.value.repo?.defaultBranch
          ?.takeIf { branchName -> branches.isEmpty() || branches.any { it.name == branchName } }
        ?: branches.firstOrNull()?.name
        ?: _uiState.value.selectedBranch

      _uiState.update { it.copy(branches = branches, selectedBranch = activeBranch) }

      loadBranchScopedData(owner, repoName, activeBranch, _uiState.value.currentPath)
      _uiState.update { it.copy(isLoading = false) }

      val targetFile = pendingInitialFilePath
      if (!targetFile.isNullOrBlank()) {
        pendingInitialFilePath = null
        openFile(targetFile)
      }
    }
  }

  private suspend fun loadBranchScopedData(
    owner: String,
    repoName: String,
    branch: String,
    path: String,
  ) = coroutineScope {
    val filterState = _uiState.value.issueFilterState
    val filesJob = async { repository.fetchDirectoryContents(owner, repoName, path, branch) }
    val readmeJob = async { repository.fetchReadmeText(owner, repoName, branch) }
    val commitsJob = async { repository.fetchCommits(owner, repoName, branch) }
    val issuesJob = async { repository.fetchIssues(owner, repoName, filterState) }
    val pullsJob = async { repository.fetchPullRequests(owner, repoName, filterState) }
    val langsJob = async { ecosystemRepository.fetchLanguages(owner, repoName) }
    val collabJob = async { ecosystemRepository.fetchCollaborators(owner, repoName) }
    val runsJob = async { ecosystemRepository.fetchWorkflowRuns(owner, repoName) }
    val workflowsJob = async { ecosystemRepository.fetchWorkflows(owner, repoName) }
    val artifactsJob = async { ecosystemRepository.fetchRepoArtifacts(owner, repoName) }
    val releasesJob = async { ecosystemRepository.fetchReleases(owner, repoName) }

    val filesRes = filesJob.await()
    val workflowsList = workflowsJob.await().getOrDefault(emptyList())
    val apkWfPaths = ApkBuildFilterHelper.filterApkWorkflows(workflowsList).map { it.path }
    val hasPushTrigger = ecosystemRepository.inspectApkWorkflowPushTrigger(owner, repoName, branch, apkWfPaths)
    val runs = runsJob.await().getOrDefault(emptyList())
    val rawArtifacts = artifactsJob.await().getOrDefault(emptyList())
    val artifacts = rawArtifacts.filter { ApkBuildFilterHelper.isApkArtifact(it, runs) }
    val groupedArtifacts = artifacts.filter { it.workflowRun != null }.groupBy { it.workflowRun!!.id }
    val localApks = ApkInstallerHelper.listLocalApksForRepo(getApplication(), owner, repoName)
    val isOfflineFallbackError = if (!networkMonitor.isOnline.value && filesRes.isSuccess) null else filesRes.exceptionOrNull()?.message

    _uiState.update {
      it.copy(
        files = filesRes.getOrDefault(emptyList()),
        readmeText = readmeJob.await().getOrDefault(""),
        commits = commitsJob.await().getOrDefault(emptyList()),
        issues = issuesJob.await().getOrDefault(emptyList()),
        pullRequests = pullsJob.await().getOrDefault(emptyList()),
        languages = langsJob.await().getOrDefault(emptyMap()),
        collaborators = collabJob.await().getOrDefault(emptyList()),
        workflows = workflowsList,
        workflowRuns = runs,
        repoArtifacts = artifacts,
        runArtifactsMap = it.runArtifactsMap + groupedArtifacts,
        localApkFiles = localApks,
        apkWorkflowHasPushTrigger = hasPushTrigger,
        releases = releasesJob.await().getOrDefault(emptyList()),
        errorMessage = isOfflineFallbackError,
      )
    }

    refreshLocalApkDetailsAsync(localApks)
    loadAndroidProjectIdentityInternal(owner, repoName, branch)

    val targetRun = _uiState.value.selectedTelemetryRunId?.let { id ->
      runs.firstOrNull { it.id == id }
    } ?: runs.firstOrNull { ApkBuildFilterHelper.isApkBuildWorkflowRun(it) }
      ?: runs.firstOrNull { !ApkBuildFilterHelper.isPagesWorkflowRun(it) }
    if (targetRun != null) {
      fetchRunTelemetryInternal(
        owner = owner,
        repoName = repoName,
        run = targetRun,
        matchedArtifact = groupedArtifacts[targetRun.id]?.firstOrNull(),
      )
    }

    val activeWorkflowId = runs.firstOrNull {
      ApkBuildFilterHelper.isApkBuildWorkflowRun(it) &&
        (it.status == "queued" || it.status == "in_progress" || it.status == "waiting")
    }?.workflowId
    if (activeWorkflowId != null) {
      startApkBuildPolling(initialFastPolls = 0, workflowId = activeWorkflowId)
    }
  }

  fun selectBranch(branch: String) {
    val state = _uiState.value
    if (branch == state.selectedBranch) return
    viewModelScope.launch {
      _uiState.update { it.copy(selectedBranch = branch, currentPath = "", isLoading = true) }
      loadBranchScopedData(state.owner, state.repoName, branch, "")
      _uiState.update { it.copy(isLoading = false) }
    }
  }

  fun createBranch(newBranchName: String) {
    val state = _uiState.value
    val baseSha = state.branches.firstOrNull { it.name == state.selectedBranch }?.commit?.sha
      ?: state.commits.firstOrNull()?.sha
    if (baseSha.isNullOrBlank()) {
      _uiState.update {
        it.copy(errorMessage = "Empty repository has no commits yet. Create a file first before creating a branch.")
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      repository.createBranch(state.owner, state.repoName, newBranchName, baseSha)
        .onSuccess { createdBranch ->
          val branches = repository.fetchBranches(state.owner, state.repoName).getOrDefault(state.branches)
          _uiState.update {
            it.copy(
              branches = branches,
              selectedBranch = createdBranch,
              currentPath = "",
              statusMessage = "Branch '$createdBranch' created",
            )
          }
          loadBranchScopedData(state.owner, state.repoName, createdBranch, "")
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Failed to create branch") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun deleteBranch(branchName: String) {
    val state = _uiState.value
    val defaultBranch = state.repo?.defaultBranch ?: "main"
    if (branchName == defaultBranch) {
      _uiState.update { it.copy(errorMessage = "Cannot delete the default branch '$defaultBranch'.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      repository.deleteBranch(state.owner, state.repoName, branchName)
        .onSuccess {
          val branches = repository.fetchBranches(state.owner, state.repoName)
            .getOrDefault(state.branches.filterNot { it.name == branchName })
          val nextBranch = if (state.selectedBranch == branchName) defaultBranch else state.selectedBranch
          _uiState.update {
            it.copy(
              branches = branches,
              selectedBranch = nextBranch,
              statusMessage = "Deleted branch '$branchName'",
            )
          }
          loadBranchScopedData(state.owner, state.repoName, nextBranch, "")
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Delete branch failed") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun openCommitDetail(sha: String) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingCommitDetail = true, errorMessage = null) }
      repository.fetchCommitDetail(state.owner, state.repoName, sha)
        .onSuccess { detail ->
          _uiState.update { it.copy(isLoadingCommitDetail = false, selectedCommitDetail = detail) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isLoadingCommitDetail = false, errorMessage = err.message ?: "Commit diff unavailable")
          }
        }
    }
  }

  fun closeCommitDetail() {
    _uiState.update { it.copy(selectedCommitDetail = null) }
  }

  fun saveForOffline() {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    TransferForegroundService.startSaveRepoOffline(
      context = getApplication(),
      owner = state.owner,
      repo = state.repoName,
      branch = state.selectedBranch,
    )
  }

  fun navigateToFolder(path: String) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(currentPath = path, isLoading = true) }
      val filesRes = repository.fetchDirectoryContents(state.owner, state.repoName, path, state.selectedBranch)
      _uiState.update {
        it.copy(
          files = filesRes.getOrDefault(emptyList()),
          errorMessage = filesRes.exceptionOrNull()?.message,
          isLoading = false,
        )
      }
    }
  }

  fun navigateUpFolder() {
    val current = _uiState.value.currentPath.trim('/')
    if (current.isEmpty()) return
    val parent = current.substringBeforeLast('/', "")
    navigateToFolder(parent)
  }

  fun openFile(path: String) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      repository.fetchFileText(state.owner, state.repoName, path, state.selectedBranch)
        .onSuccess { (dto, text) ->
          _uiState.update {
            it.copy(openFile = OpenFileState(path = dto.path, sha = dto.sha, content = text, isNewFile = false))
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Could not open file") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun openNewFileDraft(fileName: String) {
    val cleanName = fileName.trim().trimStart('/')
    if (cleanName.isEmpty()) return
    val fullPath = listOf(_uiState.value.currentPath.trim('/'), cleanName)
      .filter { it.isNotEmpty() }
      .joinToString("/")
    _uiState.update {
      it.copy(openFile = OpenFileState(path = fullPath, sha = "", content = "", isNewFile = true))
    }
  }

  fun closeOpenFile() {
    _uiState.update { it.copy(openFile = null) }
  }

  fun commitOpenFile(updatedContent: String, commitMessage: String) {
    val state = _uiState.value
    val file = state.openFile ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      repository.commitFileChange(
        owner = state.owner,
        repo = state.repoName,
        path = file.path,
        contentText = updatedContent,
        commitMessage = commitMessage,
        existingSha = file.sha.takeIf { !file.isNewFile && it.isNotEmpty() },
        branch = state.selectedBranch,
      ).onSuccess { newSha ->
        _uiState.update {
          it.copy(
            openFile = file.copy(sha = newSha, content = updatedContent, isNewFile = false),
            statusMessage = "Committed ${file.path}",
          )
        }
        loadBranchScopedData(state.owner, state.repoName, state.selectedBranch, state.currentPath)
      }.onFailure { err ->
        _uiState.update { it.copy(errorMessage = err.message ?: "Commit failed") }
      }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun deleteOpenFile(commitMessage: String) {
    val state = _uiState.value
    val file = state.openFile ?: return
    if (file.isNewFile || file.sha.isEmpty()) {
      closeOpenFile()
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      repository.deleteFile(
        owner = state.owner,
        repo = state.repoName,
        path = file.path,
        sha = file.sha,
        branch = state.selectedBranch,
        commitMessage = commitMessage,
      ).onSuccess {
        _uiState.update { it.copy(openFile = null, statusMessage = "Deleted ${file.path}") }
        loadBranchScopedData(state.owner, state.repoName, state.selectedBranch, state.currentPath)
      }.onFailure { err ->
        _uiState.update { it.copy(errorMessage = err.message ?: "Delete file failed") }
      }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun updateRepositorySettings(
    newName: String,
    description: String,
    homepage: String,
    isPrivate: Boolean,
    defaultBranch: String,
    archived: Boolean,
    hasIssues: Boolean,
    hasWiki: Boolean,
    topicsRaw: String,
  ) {
    val state = _uiState.value
    val topics = topicsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      repository.updateRepository(
        owner = state.owner,
        repo = state.repoName,
        newName = newName,
        description = description,
        homepage = homepage,
        isPrivate = isPrivate,
        defaultBranch = defaultBranch,
        archived = archived,
        hasIssues = hasIssues,
        hasWiki = hasWiki,
        topics = topics,
      ).onSuccess { updated ->
        initializedKey = "${updated.ownerLogin}/${updated.name}|${preferredInitialBranch.orEmpty()}||"
        _uiState.update {
          it.copy(
            owner = updated.ownerLogin,
            repoName = updated.name,
            repo = updated,
            statusMessage = "Updated ${updated.fullName}",
          )
        }
      }.onFailure { err ->
        _uiState.update { it.copy(errorMessage = err.message ?: "Failed to save settings") }
      }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun deleteCurrentRepository() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      repository.deleteRepository(state.owner, state.repoName)
        .onSuccess {
          _uiState.update { it.copy(deletedSuccessfully = true, statusMessage = "Repository deleted") }
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Delete failed") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun toggleStar() {
    val fullName = _uiState.value.repo?.fullName ?: "${_uiState.value.owner}/${_uiState.value.repoName}"
    viewModelScope.launch {
      repository.toggleStar(fullName)
        .onSuccess { starred ->
          _uiState.update { it.copy(statusMessage = if (starred) "Starred repository" else "Removed star") }
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message) }
        }
    }
  }

  fun forkCurrentRepository(
    onForked: (forkedOwner: String, forkedRepo: String) -> Unit = { _, _ -> },
  ) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      repository.forkRepository(state.owner, state.repoName)
        .onSuccess { forked ->
          _uiState.update { it.copy(statusMessage = "Forked to ${forked.fullName}") }
          onForked(forked.ownerLogin, forked.name)
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message ?: "Fork failed") } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun loadIssues(filterState: String) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(issueFilterState = filterState, isBusyAction = true) }
      coroutineScope {
        val issuesJob = async { repository.fetchIssues(state.owner, state.repoName, filterState) }
        val pullsJob = async { repository.fetchPullRequests(state.owner, state.repoName, filterState) }
        val issuesRes = issuesJob.await()
        val pullsRes = pullsJob.await()
        _uiState.update {
          it.copy(
            issues = issuesRes.getOrDefault(it.issues),
            pullRequests = pullsRes.getOrDefault(it.pullRequests),
            errorMessage = issuesRes.exceptionOrNull()?.message ?: pullsRes.exceptionOrNull()?.message,
          )
        }
      }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun createIssue(title: String, body: String) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      repository.createIssue(state.owner, state.repoName, title, body)
        .onSuccess { created ->
          _uiState.update { it.copy(statusMessage = "Issue #${created.number} created") }
          loadIssues(state.issueFilterState)
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message) } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun toggleIssueState(issue: IssueDto) {
    val state = _uiState.value
    val nextState = if (issue.state == "open") "closed" else "open"
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      repository.updateIssueState(state.owner, state.repoName, issue.number, nextState)
        .onSuccess {
          _uiState.update { it.copy(statusMessage = "Issue #${issue.number} $nextState") }
          loadIssues(state.issueFilterState)
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message) } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun exportZipToUri(uri: Uri) {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    TransferForegroundService.startExportRepoZip(
      context = getApplication(),
      owner = state.owner,
      repo = state.repoName,
      branch = state.selectedBranch,
      destUri = uri,
      fromDetailScreen = true,
    )
  }

  fun shareZipArchive(onReadyToShare: (File) -> Unit) {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    val id = TransferForegroundService.startShareRepoZip(
      context = getApplication(),
      owner = state.owner,
      repo = state.repoName,
      branch = state.selectedBranch,
    )
    pendingShareCallbacks[id] = onReadyToShare
  }

  fun importZipIntoBranch(uri: Uri, commitMessage: String) {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    TransferForegroundService.startImportZipToExistingRepo(
      context = getApplication(),
      zipUri = uri,
      owner = state.owner,
      repo = state.repoName,
      branch = state.selectedBranch,
      commitMessage = commitMessage,
    )
  }

  fun dismissTransferBanner() {
    TransferProgressBus.dismiss()
  }

  fun rerunWorkflow(runId: Long) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      ecosystemRepository.rerunWorkflow(state.owner, state.repoName, runId)
        .onSuccess {
          val runs = ecosystemRepository.fetchWorkflowRuns(state.owner, state.repoName).getOrDefault(state.workflowRuns)
          _uiState.update { it.copy(workflowRuns = runs, statusMessage = "Workflow re-run triggered") }
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message ?: "Re-run failed") } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun createRelease(tagName: String, title: String, notes: String, isPrerelease: Boolean) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      ecosystemRepository.createRelease(state.owner, state.repoName, tagName, title, notes, isPrerelease)
        .onSuccess { created ->
          _uiState.update {
            it.copy(
              releases = listOf(created) + it.releases,
              statusMessage = "Published release ${created.tagName}",
            )
          }
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message ?: "Release failed") } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun deleteRelease(releaseId: Long) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      ecosystemRepository.deleteRelease(state.owner, state.repoName, releaseId)
        .onSuccess {
          _uiState.update {
            it.copy(
              releases = it.releases.filterNot { rel -> rel.id == releaseId },
              statusMessage = "Release deleted",
            )
          }
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message ?: "Delete release failed") } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun createPullRequest(title: String, headBranch: String, baseBranch: String, body: String) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      ecosystemRepository.createPullRequest(state.owner, state.repoName, title, headBranch, baseBranch, body)
        .onSuccess { pr ->
          _uiState.update {
            it.copy(
              pullRequests = listOf(pr) + it.pullRequests,
              statusMessage = "Opened PR #${pr.number}",
            )
          }
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message ?: "Could not open PR") } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun mergePullRequest(pullNumber: Int, mergeMethod: String) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      ecosystemRepository.mergePullRequest(state.owner, state.repoName, pullNumber, mergeMethod)
        .onSuccess {
          _uiState.update {
            it.copy(
              pullRequests = it.pullRequests.filterNot { pr -> pr.number == pullNumber },
              statusMessage = "Merged PR #$pullNumber ($mergeMethod)",
            )
          }
          loadBranchScopedData(state.owner, state.repoName, state.selectedBranch, state.currentPath)
        }
        .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message ?: "Merge failed") } }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun setupApkBuildWorkflowAndTrigger(triggerImmediately: Boolean = true) {
    val state = _uiState.value
    if (triggerImmediately) {
      _uiState.update {
        it.copy(
          errorMessage = null,
          selectedTelemetryRunId = null,
          isPollingApkBuild = true,
          statusMessage = "Auto-setting up & building APK for '${state.selectedBranch}'...",
        )
      }
      TransferForegroundService.startOneTapBuildAndInstall(
        context = getApplication(),
        owner = state.owner,
        repo = state.repoName,
        branch = state.selectedBranch,
      )
      viewModelScope.launch {
        delay(2_200L)
        refreshActionsAndArtifacts()
      }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      ecosystemRepository.installApkBuildWorkflow(state.owner, state.repoName, state.selectedBranch)
        .onSuccess {
          var workflows = emptyList<com.jhdev.github.data.remote.WorkflowDto>()
          repeat(3) { attempt ->
            delay(if (attempt == 0) 900L else 1000L)
            workflows = ecosystemRepository.fetchWorkflows(state.owner, state.repoName).getOrDefault(emptyList())
            val apkWorkflows = ApkBuildFilterHelper.filterApkWorkflows(workflows)
            if (apkWorkflows.any { wf -> wf.path.contains("build-apk", ignoreCase = true) }) {
              return@repeat
            }
          }
          _uiState.update {
            it.copy(
              workflows = workflows,
              apkWorkflowHasPushTrigger = false,
              statusMessage = "Updated build-apk.yml — builds now run only on click.",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Failed to add APK workflow") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun triggerApkBuild(workflowId: Long? = null) {
    val state = _uiState.value
    val apkWorkflows = ApkBuildFilterHelper.filterApkWorkflows(state.workflows)
    if (workflowId == null || apkWorkflows.size <= 1) {
      _uiState.update {
        it.copy(
          errorMessage = null,
          selectedTelemetryRunId = null,
          isPollingApkBuild = true,
          statusMessage = "Building APK for ${state.owner}/${state.repoName} in background...",
        )
      }
      TransferForegroundService.startOneTapBuildAndInstall(
        context = getApplication(),
        owner = state.owner,
        repo = state.repoName,
        branch = state.selectedBranch,
      )
      return
    }

    val targetWorkflow = apkWorkflows.firstOrNull { it.id == workflowId }
      ?: apkWorkflows.firstOrNull { it.path.contains("build-apk", ignoreCase = true) }
      ?: apkWorkflows.firstOrNull {
        it.name.contains("apk", ignoreCase = true) ||
          it.name.contains("android", ignoreCase = true) ||
          it.name.contains("build", ignoreCase = true)
      }
      ?: apkWorkflows.firstOrNull()

    if (targetWorkflow == null) {
      setupApkBuildWorkflowAndTrigger(triggerImmediately = true)
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      ecosystemRepository.triggerApkBuildWorkflow(state.owner, state.repoName, targetWorkflow.id, state.selectedBranch)
        .onSuccess {
          _uiState.update {
            it.copy(
              selectedTelemetryRunId = null,
              statusMessage = "APK build started via '${targetWorkflow.name}' on '${state.selectedBranch}'",
            )
          }
          startApkBuildPolling(initialFastPolls = 6, workflowId = targetWorkflow.id)
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Could not start APK build") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun refreshActionsAndArtifacts() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      coroutineScope {
        val wfJob = async { ecosystemRepository.fetchWorkflows(state.owner, state.repoName) }
        val runsJob = async { ecosystemRepository.fetchWorkflowRuns(state.owner, state.repoName) }
        val artJob = async { ecosystemRepository.fetchRepoArtifacts(state.owner, state.repoName) }
        val latestWfs = wfJob.await().getOrDefault(state.workflows)
        val apkWfPaths = ApkBuildFilterHelper.filterApkWorkflows(latestWfs).map { it.path }
        val hasPushTrigger = ecosystemRepository.inspectApkWorkflowPushTrigger(
          owner = state.owner,
          repo = state.repoName,
          branch = state.selectedBranch,
          workflowPaths = apkWfPaths,
        )
        val runs = runsJob.await().getOrDefault(state.workflowRuns)
        val rawArtifacts = artJob.await().getOrDefault(state.repoArtifacts)
        val artifacts = rawArtifacts.filter { ApkBuildFilterHelper.isApkArtifact(it, runs) }
        val grouped = artifacts.filter { it.workflowRun != null }.groupBy { it.workflowRun!!.id }
        val localApks = ApkInstallerHelper.listLocalApksForRepo(getApplication(), state.owner, state.repoName)
        _uiState.update {
          it.copy(
            workflows = latestWfs,
            workflowRuns = runs,
            repoArtifacts = artifacts,
            runArtifactsMap = it.runArtifactsMap + grouped,
            apkWorkflowHasPushTrigger = hasPushTrigger,
            localApkFiles = localApks,
          )
        }
        refreshLocalApkDetailsAsync(localApks)
      }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun loadArtifactsForRun(runId: Long) {
    val state = _uiState.value
    viewModelScope.launch {
      ecosystemRepository.fetchRunArtifacts(state.owner, state.repoName, runId)
        .onSuccess { list ->
          _uiState.update { it.copy(runArtifactsMap = it.runArtifactsMap + (runId to list)) }
        }
    }
  }

  private fun startApkBuildPolling(initialFastPolls: Int = 5, workflowId: Long? = null) {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    _uiState.update { it.copy(isPollingApkBuild = true) }
    TransferForegroundService.startMonitorApkBuild(
      context = getApplication(),
      owner = state.owner,
      repo = state.repoName,
      gracePolls = initialFastPolls,
      workflowId = workflowId,
    )
  }

  fun stopApkBuildPolling(transferId: String? = null) {
    val state = _uiState.value
    TransferForegroundService.stopMonitorApkBuild(
      context = getApplication(),
      owner = state.owner,
      repo = state.repoName,
      transferId = transferId,
    )
  }

  fun selectRunTelemetry(run: WorkflowRunDto) {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    _uiState.update { it.copy(selectedTelemetryRunId = run.id) }
    val matchedArtifact = state.runArtifactsMap[run.id]?.firstOrNull()
      ?: state.repoArtifacts.firstOrNull { it.workflowRun?.id == run.id }
    fetchRunTelemetryInternal(state.owner, state.repoName, run, matchedArtifact)
  }

  private fun fetchRunTelemetryInternal(
    owner: String,
    repoName: String,
    run: WorkflowRunDto,
    matchedArtifact: ArtifactDto?,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingTelemetry = true) }
      var resolvedArtifact = matchedArtifact
      if (resolvedArtifact == null && run.conclusion.equals("success", ignoreCase = true)) {
        val fetched = ecosystemRepository.fetchRunArtifacts(owner, repoName, run.id)
          .getOrDefault(emptyList())
          .filter { ApkBuildFilterHelper.isApkArtifact(it, listOf(run)) }
        if (fetched.isNotEmpty()) {
          resolvedArtifact = fetched.firstOrNull()
          _uiState.update { it.copy(runArtifactsMap = it.runArtifactsMap + (run.id to fetched)) }
        }
      }

      val curState = _uiState.value
      val statusLabel = if (run.conclusion.equals("success", ignoreCase = true)) "Succeeded" else run.status
      val matchingApk = ApkBuildFilterHelper.findMatchingLocalApkForRun(
        artifactId = resolvedArtifact?.id,
        statusBadge = statusLabel,
        localApkFiles = curState.localApkFiles,
        pendingInstallApkFile = curState.pendingInstallApkFile,
      )
      val matchingInfo = matchingApk?.let { curState.localApkDetailsMap[it.absolutePath] }
      val localSha1 = matchingInfo?.sha1Fingerprint.orEmpty()
      val localSha256 = matchingInfo?.sha256Fingerprint.orEmpty()
      ecosystemRepository.fetchLiveBuildTelemetry(
        owner = owner,
        repo = repoName,
        run = run,
        matchedArtifact = resolvedArtifact,
        localApkSha1 = localSha1,
        localApkSha256 = localSha256,
      ).onSuccess { telemetry ->
        val enriched = enrichTelemetryWithLocalApks(telemetry, _uiState.value.localApkDetailsMap)
        _uiState.update { it.copy(liveTelemetry = enriched, isLoadingTelemetry = false) }
      }.onFailure {
        _uiState.update { it.copy(isLoadingTelemetry = false) }
      }
    }
  }

  fun loadAndroidProjectIdentity() {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    loadAndroidProjectIdentityInternal(state.owner, state.repoName, state.selectedBranch)
  }

  private fun loadAndroidProjectIdentityInternal(owner: String, repoName: String, branch: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAndroidInfo = true) }
      androidProjectRepository.inspectRepoAndroidIdentity(owner, repoName, branch)
        .onSuccess { info ->
          _uiState.update { it.copy(androidProjectInfo = info, isLoadingAndroidInfo = false) }
        }
        .onFailure {
          _uiState.update { it.copy(isLoadingAndroidInfo = false) }
        }
    }
  }

  fun applyAndroidIdentityUpdate(
    newAppName: String?,
    newApplicationId: String?,
    refactorNamespace: Boolean,
    selectedIconUri: Uri?,
    iconBgArgb: Int,
    addAdaptiveInset: Boolean,
    commitMessage: String,
    triggerBuildAfter: Boolean,
    onDone: () -> Unit = {},
  ) {
    val state = _uiState.value
    val projectInfo = state.androidProjectInfo ?: run {
      _uiState.update { it.copy(errorMessage = "Android project configuration has not loaded yet.") }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isCommittingIdentity = true,
          identityCommitProgress = "Preparing Android icon & manifest updates...",
          errorMessage = null,
        )
      }
      val iconAssets = if (selectedIconUri != null) {
        withContext(Dispatchers.IO) {
          AndroidApkMetadataReader.generateLauncherIconAssets(
            context = getApplication(),
            imageUri = selectedIconUri,
            modulePrefix = projectInfo.modulePrefix,
            backgroundColorArgb = iconBgArgb,
            addAdaptiveSafeInset = addAdaptiveInset,
          )
        }.getOrElse { err ->
          _uiState.update {
            it.copy(
              isCommittingIdentity = false,
              identityCommitProgress = "",
              errorMessage = err.message ?: "Could not process selected icon image",
            )
          }
          return@launch
        }
      } else {
        emptyMap()
      }

      androidProjectRepository.commitAndroidIdentityChanges(
        owner = state.owner,
        repo = state.repoName,
        branch = state.selectedBranch,
        projectInfo = projectInfo,
        newAppName = newAppName,
        newApplicationId = newApplicationId,
        refactorNamespaceAndPackages = refactorNamespace,
        iconFilesToWrite = iconAssets,
        commitMessage = commitMessage,
        onProgress = { msg ->
          _uiState.update { it.copy(identityCommitProgress = msg) }
        },
      ).onSuccess { count ->
        _uiState.update {
          it.copy(
            isCommittingIdentity = false,
            identityCommitProgress = "",
            statusMessage = "Updated $count Android project file(s) on '${state.selectedBranch}'",
          )
        }
        onDone()
        loadBranchScopedData(state.owner, state.repoName, state.selectedBranch, state.currentPath)
        if (triggerBuildAfter) {
          val latestState = _uiState.value
          if (latestState.apkWorkflowHasPushTrigger) {
            val apkWorkflows = ApkBuildFilterHelper.filterApkWorkflows(latestState.workflows)
            val targetWorkflow = apkWorkflows.firstOrNull { it.path.contains("build-apk", ignoreCase = true) }
              ?: apkWorkflows.firstOrNull()
            _uiState.update {
              it.copy(
                selectedTelemetryRunId = null,
                statusMessage = "Updated Android config — monitoring push-triggered APK build on '${latestState.selectedBranch}'.",
              )
            }
            startApkBuildPolling(initialFastPolls = 6, workflowId = targetWorkflow?.id)
          } else {
            delay(500)
            triggerApkBuild()
          }
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isCommittingIdentity = false,
            identityCommitProgress = "",
            errorMessage = err.message ?: "Failed to commit Android identity updates",
          )
        }
      }
    }
  }

  private fun refreshLocalApkDetailsAsync(files: List<File>) {
    if (files.isEmpty()) return
    viewModelScope.launch {
      val inspectedMap = withContext(Dispatchers.IO) {
        files.mapNotNull { file ->
          AndroidApkMetadataReader.inspectApkFile(getApplication(), file)?.let { info ->
            file.absolutePath to info
          }
        }.toMap()
      }
      if (inspectedMap.isNotEmpty()) {
        _uiState.update { cur ->
          val mergedMap = cur.localApkDetailsMap + inspectedMap
          val updatedTelemetry = cur.liveTelemetry?.let { enrichTelemetryWithLocalApks(it, mergedMap) }
          cur.copy(
            localApkDetailsMap = mergedMap,
            liveTelemetry = updatedTelemetry,
          )
        }
      }
    }
  }

  private fun enrichTelemetryWithLocalApks(
    telemetry: CloudBuildTelemetry,
    detailsMap: Map<String, ApkDetailedInfo>,
  ): CloudBuildTelemetry {
    if (!telemetry.statusBadge.equals("Succeeded", ignoreCase = true)) return telemetry
    val artifactId = telemetry.apkArtifactId ?: return telemetry
    if (telemetry.sha1.isNotBlank() && telemetry.sha256.isNotBlank()) return telemetry
    val info = detailsMap.entries
      .firstOrNull { (path, details) ->
        ApkBuildFilterHelper.isFileMatchingArtifact(path, artifactId) && details.sha1Fingerprint.isNotBlank()
      }
      ?.value ?: return telemetry
    return telemetry.copy(
      sha1 = telemetry.sha1.ifBlank { info.sha1Fingerprint },
      sha256 = telemetry.sha256.ifBlank { info.sha256Fingerprint },
    )
  }

  fun downloadArtifactApk(
    artifact: ArtifactDto,
    onReady: (File) -> Unit = {},
  ) {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    _uiState.update {
      it.copy(
        isDownloadingApk = true,
        apkDownloadProgress = 4,
        apkDownloadLabel = "Downloading ${artifact.name}...",
        errorMessage = null,
      )
    }
    val transferId = TransferForegroundService.startDownloadArtifactApk(
      context = getApplication(),
      owner = state.owner,
      repo = state.repoName,
      artifact = artifact,
    )
    pendingApkCallbacks[transferId] = onReady
  }

  fun downloadReleaseApk(
    asset: ReleaseAssetDto,
    onReady: (File) -> Unit = {},
  ) {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    _uiState.update {
      it.copy(
        isDownloadingApk = true,
        apkDownloadProgress = 4,
        apkDownloadLabel = "Downloading ${asset.name}...",
        errorMessage = null,
      )
    }
    val transferId = TransferForegroundService.startDownloadReleaseApk(
      context = getApplication(),
      owner = state.owner,
      repo = state.repoName,
      asset = asset,
    )
    pendingApkCallbacks[transferId] = onReady
  }

  fun exportLocalApkToUri(apkFile: File, destUri: Uri) {
    val state = _uiState.value
    TransferForegroundService.startSaveLocalApk(
      context = getApplication(),
      sourceFile = apkFile,
      destUri = destUri,
      owner = state.owner,
      repo = state.repoName,
    )
  }

  fun setPendingInstallApk(apkFile: File?) {
    _uiState.update { it.copy(pendingInstallApkFile = apkFile) }
  }

  fun inspectWorkflowRunError(run: WorkflowRunDto) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true) }
      ecosystemRepository.fetchFailedWorkflowRunReport(state.owner, state.repoName, run.id)
        .onSuccess { report ->
          val title = run.displayTitle ?: run.name ?: "Build #${run.runNumber}"
          val entry = ErrorDiagnosticsBus.record(
            source = "GitHub Actions Build",
            summary = "$title (${run.conclusion ?: run.status})",
            details = report,
            repoFullName = "${state.owner}/${state.repoName}",
          )
          ErrorDiagnosticsBus.openInspector(entry)
        }
        .onFailure { err ->
          val msg = err.message ?: "Failed to fetch workflow error logs"
          _uiState.update { it.copy(errorMessage = msg) }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun loadRepoHooks() {
    val state = _uiState.value
    if (state.owner.isBlank() || state.repoName.isBlank()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingHooks = true, hooksNotice = null) }
      accessRepository.fetchRepoHooks(state.owner, state.repoName)
        .onSuccess { list ->
          _uiState.update { it.copy(hooks = list, isLoadingHooks = false, hooksNotice = null) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingHooks = false,
              hooksNotice = err.message ?: "Webhooks unavailable",
            )
          }
        }
    }
  }

  fun createRepoHook(payloadUrl: String, events: List<String>) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      accessRepository.createRepoHook(state.owner, state.repoName, payloadUrl, events)
        .onSuccess { created ->
          _uiState.update {
            it.copy(
              hooks = listOf(created) + it.hooks,
              hooksNotice = null,
              statusMessage = "Webhook created (${created.config.url})",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Failed to create webhook") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun pingRepoHook(hookId: Long) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      accessRepository.pingRepoHook(state.owner, state.repoName, hookId)
        .onSuccess {
          _uiState.update { it.copy(statusMessage = "Ping test sent to webhook #$hookId") }
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Webhook ping failed") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun deleteRepoHook(hookId: Long) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
      accessRepository.deleteRepoHook(state.owner, state.repoName, hookId)
        .onSuccess {
          _uiState.update {
            it.copy(
              hooks = it.hooks.filterNot { h -> h.id == hookId },
              statusMessage = "Deleted webhook #$hookId",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Failed to delete webhook") }
        }
      _uiState.update { it.copy(isBusyAction = false) }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  override fun onCleared() {
    super.onCleared()
    pendingApkCallbacks.clear()
    pendingShareCallbacks.clear()
  }
}
