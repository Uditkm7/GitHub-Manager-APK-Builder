package com.jhdev.github.ui.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.local.SyncActivityEntity
import com.jhdev.github.data.local.UserSessionPrefs
import com.jhdev.github.data.remote.CodespaceDto
import com.jhdev.github.data.remote.GistDto
import com.jhdev.github.data.remote.GitHubEventDto
import com.jhdev.github.data.remote.GitHubGpgKeyDto
import com.jhdev.github.data.remote.GitHubKeyDto
import com.jhdev.github.data.remote.GitHubOrgDto
import com.jhdev.github.data.remote.GitHubPackageDto
import com.jhdev.github.data.remote.NotificationDto
import com.jhdev.github.data.remote.PagesDto
import com.jhdev.github.data.remote.UserEmailDto
import com.jhdev.github.data.repository.GitHubAccessRepository
import com.jhdev.github.data.repository.GitHubEcosystemRepository
import com.jhdev.github.data.repository.GitHubRepository
import com.jhdev.github.data.repository.OfflineCacheSummary
import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.sync.RepoSyncWorker
import com.jhdev.github.sync.TransferActionKind
import com.jhdev.github.sync.TransferForegroundService
import com.jhdev.github.sync.TransferProgressBus
import com.jhdev.github.ui.theme.ThemePreference
import com.jhdev.github.util.AndroidApkMetadataReader
import com.jhdev.github.util.ApkBuildFilterHelper
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class RepoFilter(val label: String) {
  ALL("All"),
  PUBLIC("Public"),
  PRIVATE("Private"),
  OFFLINE("Offline"),
  STARRED("Starred"),
  FORK("Forks"),
  ARCHIVED("Archived"),
}

enum class RepoSort(val label: String) {
  PUSHED("Recently Pushed"),
  STARS("Most Stars"),
  NAME("Name A-Z"),
}

data class OAuthDevicePrompt(
  val userCode: String,
  val verificationUri: String,
  val clientId: String,
  val deviceCode: String,
)

data class WebDeployUiState(
  val isDeploying: Boolean = false,
  val isCheckingPages: Boolean = false,
  val activePages: PagesDto? = null,
  val deployedUrl: String? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
)

data class EcosystemUiState(
  val notifications: List<NotificationDto> = emptyList(),
  val gists: List<GistDto> = emptyList(),
  val userEvents: List<GitHubEventDto> = emptyList(),
  val orgs: List<GitHubOrgDto> = emptyList(),
  val globalSearchResults: List<CachedRepoEntity> = emptyList(),
  val isLoadingEcosystem: Boolean = false,
  val isSearchingGlobal: Boolean = false,
  val rateLimitRemaining: Int? = null,
  val rateLimitLimit: Int? = null,
  val gistStatusMessage: String? = null,
  val gistErrorMessage: String? = null,
) {
  val unreadNotificationsCount: Int
    get() = notifications.count { it.unread }
}

data class MainUiState(
  val session: UserSessionPrefs = UserSessionPrefs(),
  val repos: List<CachedRepoEntity> = emptyList(),
  val filteredRepos: List<CachedRepoEntity> = emptyList(),
  val offlineRepoKeys: Set<String> = emptySet(),
  val isOnline: Boolean = true,
  val syncActivities: List<SyncActivityEntity> = emptyList(),
  val searchQuery: String = "",
  val selectedFilter: RepoFilter = RepoFilter.ALL,
  val selectedSort: RepoSort = RepoSort.PUSHED,
  val isLoading: Boolean = false,
  val isSyncing: Boolean = false,
  val isAddingAccount: Boolean = false,
  val oauthPrompt: OAuthDevicePrompt? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val isHydratingSession: Boolean = true,
  val activeTransfer: ActiveTransferStatus? = null,
  val activeTransfers: List<ActiveTransferStatus> = emptyList(),
  val isTransferBubbleHidden: Boolean = false,
  val ecosystem: EcosystemUiState = EcosystemUiState(),
  val webDeploy: WebDeployUiState = WebDeployUiState(),
  val offlineCacheSummary: OfflineCacheSummary = OfflineCacheSummary(),
  val readyInstallApks: List<ReadyApkItem> = emptyList(),
)

data class ReadyApkItem(
  val file: File,
  val fileName: String,
  val appLabel: String,
  val packageName: String,
  val versionName: String,
  val sizeBytes: Long,
  val owner: String?,
  val repo: String?,
  val updatedAtMs: Long,
)

data class AccessCenterUiState(
  val isLoading: Boolean = false,
  val isBusy: Boolean = false,
  val emails: List<UserEmailDto> = emptyList(),
  val sshKeys: List<GitHubKeyDto> = emptyList(),
  val sshSigningKeys: List<GitHubKeyDto> = emptyList(),
  val gpgKeys: List<GitHubGpgKeyDto> = emptyList(),
  val codespaces: List<CodespaceDto> = emptyList(),
  val packages: List<GitHubPackageDto> = emptyList(),
  val selectedPackageType: String = "container",
  val selectedOrgName: String? = null,
  val orgRepos: List<CachedRepoEntity> = emptyList(),
  val sectionWarnings: Map<String, String> = emptyMap(),
  val statusMessage: String? = null,
  val errorMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = GitHubRepository.getInstance(application)
  private val ecosystemRepository = GitHubEcosystemRepository(application)
  private val accessRepository = GitHubAccessRepository(application)
  private val networkMonitor = NetworkMonitor.getInstance(application)

  private val searchQuery = MutableStateFlow("")
  private val selectedFilter = MutableStateFlow(RepoFilter.ALL)
  private val selectedSort = MutableStateFlow(RepoSort.PUSHED)
  private val isLoading = MutableStateFlow(false)
  private val isSyncing = MutableStateFlow(false)
  private val isAddingAccount = MutableStateFlow(false)
  private val oauthPrompt = MutableStateFlow<OAuthDevicePrompt?>(null)
  private val statusMessage = MutableStateFlow<String?>(null)
  private val errorMessage = MutableStateFlow<String?>(null)
  private val isHydratingSession = MutableStateFlow(false)
  private val ecosystemState = MutableStateFlow(EcosystemUiState())
  private val webDeployState = MutableStateFlow(WebDeployUiState())
  private val offlineCacheSummary = MutableStateFlow(OfflineCacheSummary())
  private val readyInstallApks = MutableStateFlow<List<ReadyApkItem>>(emptyList())
  private val _accessCenterState = MutableStateFlow(AccessCenterUiState())
  val accessCenterState: StateFlow<AccessCenterUiState> = _accessCenterState.asStateFlow()

  private var realtimeSyncJob: Job? = null
  private var oauthPollJob: Job? = null
  private var lastEcosystemLoginKey: String = ""
  private var lastLoopConfig: Triple<AuthMode, String, Int>? = null
  private var activeWebDeployTransferId: String? = null
  private val handledWebDeployIds = mutableSetOf<String>()
  private val handledReadyApkTransferIds = mutableSetOf<String>()
  private val dismissedReadyApkKeys = ConcurrentHashMap<String, Long>()
  private val repoByApkPath = ConcurrentHashMap<String, Pair<String, String>>()
  private var webDeployClearedByUser: Boolean = false
  private val pendingZipImportCallbacks = linkedMapOf<String, (String) -> Unit>()

  private val filterParamsFlow = combine(
    searchQuery,
    selectedFilter,
    selectedSort,
    repository.offlineRepoKeysFlow,
    networkMonitor.isOnline,
  ) { query, filter, sort, offlineKeys, isOnline ->
    FilterAndNetworkBundle(query, filter, sort, offlineKeys, isOnline)
  }

  private val busyFlagsFlow = combine(
    isLoading,
    isSyncing,
    isAddingAccount,
    oauthPrompt,
    statusMessage,
    errorMessage,
    ecosystemState,
    isHydratingSession,
    TransferProgressBus.activeTransfers,
    TransferProgressBus.isBubbleHidden,
    webDeployState,
    offlineCacheSummary,
    readyInstallApks,
  ) { args ->
    @Suppress("UNCHECKED_CAST")
    val transfersList = args[8] as List<ActiveTransferStatus>
    @Suppress("UNCHECKED_CAST")
    val readyApksList = args[12] as List<ReadyApkItem>
    BusyUiBundle(
      isLoading = args[0] as Boolean,
      isSyncing = args[1] as Boolean,
      isAddingAccount = args[2] as Boolean,
      oauthPrompt = args[3] as OAuthDevicePrompt?,
      statusMessage = args[4] as String?,
      errorMessage = args[5] as String?,
      ecosystem = args[6] as EcosystemUiState,
      isHydratingSession = args[7] as Boolean,
      activeTransfers = transfersList,
      activeTransfer = transfersList.lastOrNull { it.isRunning } ?: transfersList.lastOrNull(),
      isBubbleHidden = args[9] as Boolean,
      webDeploy = args[10] as WebDeployUiState,
      offlineCacheSummary = args[11] as OfflineCacheSummary,
      readyInstallApks = readyApksList,
    )
  }

  val uiState: StateFlow<MainUiState> = combine(
    repository.sessionFlow,
    repository.reposFlow,
    repository.syncActivityFlow,
    filterParamsFlow,
    busyFlagsFlow,
  ) { session, repos, activities, filterNet, busy ->
    val filtered = applyFilterAndSort(
      repos = repos,
      query = filterNet.query,
      filter = filterNet.filter,
      sort = filterNet.sort,
      offlineKeys = filterNet.offlineKeys,
    )
    MainUiState(
      session = session,
      repos = repos,
      filteredRepos = filtered,
      offlineRepoKeys = filterNet.offlineKeys,
      isOnline = filterNet.isOnline,
      syncActivities = activities,
      searchQuery = filterNet.query,
      selectedFilter = filterNet.filter,
      selectedSort = filterNet.sort,
      isLoading = busy.isLoading,
      isSyncing = busy.isSyncing,
      isAddingAccount = busy.isAddingAccount,
      oauthPrompt = busy.oauthPrompt,
      statusMessage = busy.statusMessage,
      errorMessage = busy.errorMessage,
      isHydratingSession = busy.isHydratingSession,
      activeTransfer = busy.activeTransfer,
      activeTransfers = busy.activeTransfers,
      isTransferBubbleHidden = busy.isBubbleHidden,
      ecosystem = busy.ecosystem,
      webDeploy = busy.webDeploy,
      offlineCacheSummary = busy.offlineCacheSummary,
      readyInstallApks = busy.readyInstallApks,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = MainUiState(
      session = repository.readBootstrapSession(),
      isHydratingSession = false,
    ),
  )

  init {
    refreshReadyInstallApks()
    viewModelScope.launch {
      repository.offlineCacheChangeFlow.collect {
        offlineCacheSummary.value = repository.computeOfflineCacheSummary()
      }
    }
    viewModelScope.launch {
      repository.sessionFlow.collect { session ->
        isHydratingSession.value = false

        val loopConfig = Triple(session.authMode, session.activeAccountKey, session.syncIntervalSeconds)
        if (loopConfig != lastLoopConfig) {
          lastLoopConfig = loopConfig
          restartRealtimeSyncLoop(session.authMode, session.syncIntervalSeconds)
        }

        if (session.authMode != AuthMode.NONE) {
          val loginKey = "${session.activeAccountKey}:${session.authMode}"
          if (loginKey != lastEcosystemLoginKey) {
            lastEcosystemLoginKey = loginKey
            RepoSyncWorker.schedulePeriodicSync(getApplication())
            launch {
              delay(180L)
              refreshEcosystemData(session)
            }
          }
        } else {
          lastEcosystemLoginKey = ""
          ecosystemState.value = EcosystemUiState()
        }
      }
    }

    viewModelScope.launch {
      TransferProgressBus.activeTransfers.collect { transfers ->
        transfers.forEach { t ->
          val apkPath = t.apkFilePath
          if (!t.isRunning && t.isSuccess == true && !apkPath.isNullOrBlank() && handledReadyApkTransferIds.add(t.id)) {
            val destOwner = t.completionDestination.owner
            val destRepo = t.completionDestination.repo
            if (!destOwner.isNullOrBlank() && !destRepo.isNullOrBlank()) {
              repoByApkPath[apkPath] = destOwner to destRepo
            }
            dismissedReadyApkKeys.remove(apkPath)
            refreshReadyInstallApks()
          }
        }

        if (pendingZipImportCallbacks.isNotEmpty()) {
          val iterator = pendingZipImportCallbacks.entries.iterator()
          while (iterator.hasNext()) {
            val (tid, callback) = iterator.next()
            val transfer = transfers.firstOrNull { it.id == tid }
            if (transfer != null && !transfer.isRunning) {
              iterator.remove()
              if (transfer.isSuccess == true) {
                val dest = transfer.completionDestination
                val destOwner = dest.owner
                val destRepo = dest.repo
                if (!destOwner.isNullOrBlank() && !destRepo.isNullOrBlank()) {
                  callback("$destOwner/$destRepo")
                }
              }
            }
          }
        }

        val deployTransfer = activeWebDeployTransferId?.let { id ->
          transfers.lastOrNull { it.id == id }
        } ?: transfers.lastOrNull {
          it.actionKind == TransferActionKind.WEB_DEPLOY_EXISTING ||
            it.actionKind == TransferActionKind.WEB_DEPLOY_ZIP ||
            it.actionKind == TransferActionKind.WEB_DEPLOY_HTML
        }
        if (deployTransfer == null || (webDeployClearedByUser && deployTransfer.id != activeWebDeployTransferId)) {
          return@collect
        }
        if (deployTransfer.isRunning) {
          webDeployState.update {
            it.copy(
              isDeploying = true,
              errorMessage = null,
              statusMessage = "${deployTransfer.stageDetail} (${deployTransfer.progressPercent}%)",
            )
          }
        } else if (handledWebDeployIds.add(deployTransfer.id)) {
          if (deployTransfer.isSuccess == true) {
            webDeployState.update {
              it.copy(
                isDeploying = false,
                activePages = deployTransfer.deployedPages ?: it.activePages,
                deployedUrl = deployTransfer.deployedUrl ?: it.deployedUrl,
                statusMessage = deployTransfer.stageDetail,
                errorMessage = null,
              )
            }
          } else {
            webDeployState.update {
              it.copy(
                isDeploying = false,
                deployedUrl = deployTransfer.deployedUrl ?: it.deployedUrl,
                errorMessage = deployTransfer.stageDetail,
              )
            }
          }
        }
      }
    }
  }

  private fun restartRealtimeSyncLoop(authMode: AuthMode, intervalSec: Int) {
    realtimeSyncJob?.cancel()
    if (authMode == AuthMode.NONE || intervalSec <= 0) return

    realtimeSyncJob = viewModelScope.launch {
      if (networkMonitor.isOnline.value) {
        runSyncInternal(forceRefresh = false, silent = true)
      }
      while (isActive) {
        delay(intervalSec * 1000L)
        if (networkMonitor.isOnline.value) {
          runSyncInternal(forceRefresh = false, silent = true)
        }
      }
    }
  }

  private fun applyFilterAndSort(
    repos: List<CachedRepoEntity>,
    query: String,
    filter: RepoFilter,
    sort: RepoSort,
    offlineKeys: Set<String>,
  ): List<CachedRepoEntity> {
    val q = query.trim().lowercase()
    val filtered = repos.filter { repo ->
      val matchesQuery = q.isEmpty() ||
        repo.name.lowercase().contains(q) ||
        repo.description.lowercase().contains(q) ||
        repo.language.lowercase().contains(q) ||
        repo.topicsJoined.lowercase().contains(q)

      val matchesFilter = when (filter) {
        RepoFilter.ALL -> true
        RepoFilter.PUBLIC -> !repo.isPrivate
        RepoFilter.PRIVATE -> repo.isPrivate
        RepoFilter.OFFLINE -> repo.fullName in offlineKeys
        RepoFilter.STARRED -> repo.isStarred
        RepoFilter.FORK -> repo.isFork
        RepoFilter.ARCHIVED -> repo.isArchived
      }
      matchesQuery && matchesFilter
    }

    return when (sort) {
      RepoSort.PUSHED -> filtered.sortedByDescending { it.pushedAt }
      RepoSort.STARS -> filtered.sortedByDescending { it.starsCount }
      RepoSort.NAME -> filtered.sortedBy { it.name.lowercase() }
    }
  }

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun onFilterSelected(filter: RepoFilter) {
    selectedFilter.value = filter
  }

  fun onSortSelected(sort: RepoSort) {
    selectedSort.value = sort
  }

  fun clearMessages() {
    statusMessage.value = null
    errorMessage.value = null
  }

  fun clearGistMessages() {
    ecosystemState.update { it.copy(gistStatusMessage = null, gistErrorMessage = null) }
  }

  fun beginAddAccount() {
    errorMessage.value = null
    isAddingAccount.value = true
  }

  fun cancelAddAccount() {
    oauthPollJob?.cancel()
    oauthPrompt.value = null
    errorMessage.value = null
    isAddingAccount.value = false
  }

  fun signInWithToken(token: String) {
    viewModelScope.launch {
      isLoading.value = true
      errorMessage.value = null
      repository.signInWithToken(token)
        .onSuccess {
          isAddingAccount.value = false
          statusMessage.value = "Connected as @${it.userLogin}"
        }
        .onFailure { errorMessage.value = it.message ?: "Authentication failed." }
      isLoading.value = false
    }
  }

  fun signInPublicExplorer(username: String) {
    viewModelScope.launch {
      isLoading.value = true
      errorMessage.value = null
      repository.signInPublicExplorer(username)
        .onSuccess {
          isAddingAccount.value = false
          statusMessage.value = "Exploring @${it.userLogin}"
        }
        .onFailure { errorMessage.value = it.message ?: "Could not load user." }
      isLoading.value = false
    }
  }

  fun switchAccount(accountKey: String) {
    viewModelScope.launch {
      isLoading.value = true
      errorMessage.value = null
      repository.switchAccount(accountKey)
        .onSuccess { statusMessage.value = "Switched to @${it.userLogin}" }
        .onFailure { errorMessage.value = it.message ?: "Could not switch account." }
      isLoading.value = false
    }
  }

  fun removeAccount(accountKey: String) {
    viewModelScope.launch {
      isLoading.value = true
      repository.removeAccount(accountKey)
        .onSuccess { statusMessage.value = "Account removed" }
        .onFailure { errorMessage.value = it.message ?: "Could not remove account." }
      isLoading.value = false
    }
  }

  fun updateAccountToken(
    accountKey: String?,
    newToken: String,
    onResult: (Boolean, String?) -> Unit = { _, _ -> },
  ) {
    viewModelScope.launch {
      isLoading.value = true
      errorMessage.value = null
      repository.updateAccountToken(accountKey, newToken)
        .onSuccess { session ->
          statusMessage.value = "Updated API token for @${session.userLogin}"
          refreshEcosystemData(session)
          onResult(true, null)
        }
        .onFailure { err ->
          val msg = err.message ?: "Could not update API token."
          errorMessage.value = msg
          onResult(false, msg)
        }
      isLoading.value = false
    }
  }

  fun startOAuthDeviceFlow(clientId: String) {
    viewModelScope.launch {
      isLoading.value = true
      errorMessage.value = null
      repository.requestOAuthDeviceCode(clientId)
        .onSuccess { resp ->
          val prompt = OAuthDevicePrompt(
            userCode = resp.userCode,
            verificationUri = resp.verificationUri,
            clientId = clientId.trim(),
            deviceCode = resp.deviceCode,
          )
          oauthPrompt.value = prompt
          beginOAuthPolling(prompt, resp.interval.coerceAtLeast(5))
        }
        .onFailure { errorMessage.value = it.message ?: "OAuth Device Flow failed." }
      isLoading.value = false
    }
  }

  private fun beginOAuthPolling(prompt: OAuthDevicePrompt, intervalSec: Int) {
    oauthPollJob?.cancel()
    oauthPollJob = viewModelScope.launch {
      while (isActive && oauthPrompt.value != null) {
        delay(intervalSec * 1000L)
        val pollRes = repository.pollOAuthDeviceToken(prompt.clientId, prompt.deviceCode)
        pollRes.onSuccess { accessToken ->
          if (!accessToken.isNullOrBlank()) {
            oauthPrompt.value = null
            signInWithToken(accessToken)
            return@launch
          }
        }.onFailure { err ->
          oauthPrompt.value = null
          errorMessage.value = err.message ?: "OAuth authorization failed."
          return@launch
        }
      }
    }
  }

  fun cancelOAuthDeviceFlow() {
    oauthPollJob?.cancel()
    oauthPrompt.value = null
  }

  fun signOut() {
    viewModelScope.launch {
      realtimeSyncJob?.cancel()
      oauthPollJob?.cancel()
      lastLoopConfig = null
      repository.signOut()
      statusMessage.value = "Signed out"
    }
  }

  fun syncNow() {
    viewModelScope.launch {
      if (!networkMonitor.isOnline.value) {
        statusMessage.value = "Offline mode — showing cached repositories"
        return@launch
      }
      runSyncInternal(forceRefresh = true, silent = false)
    }
  }

  private suspend fun runSyncInternal(forceRefresh: Boolean, silent: Boolean) {
    if (isSyncing.value) return
    isSyncing.value = true
    repository.syncRepositories(forceRefresh)
      .onSuccess { count ->
        refreshReadyInstallApks()
        if (!silent) {
          statusMessage.value = if (count > 0) "Synced $count repositories" else "Up to date"
        }
      }
      .onFailure { err ->
        if (!silent) {
          errorMessage.value = err.message ?: "Sync failed"
        }
      }
    isSyncing.value = false
  }

  fun oneTapBuildAndInstallApk(owner: String, repo: String, branch: String) {
    if (owner.isBlank() || repo.isBlank()) return
    TransferForegroundService.startOneTapBuildAndInstall(
      context = getApplication(),
      owner = owner,
      repo = repo,
      branch = branch.ifBlank { "main" },
    )
  }

  fun createRepository(
    name: String,
    description: String,
    isPrivate: Boolean,
    autoInit: Boolean,
    gitignoreTemplate: String?,
    licenseTemplate: String?,
    onCreated: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      isLoading.value = true
      repository.createRepository(name, description, isPrivate, autoInit, gitignoreTemplate, licenseTemplate)
        .onSuccess { created ->
          statusMessage.value = "Created ${created.fullName}"
          onCreated(created.fullName)
        }
        .onFailure { errorMessage.value = it.message ?: "Failed to create repository" }
      isLoading.value = false
    }
  }

  fun deleteRepository(owner: String, repo: String) {
    viewModelScope.launch {
      isLoading.value = true
      repository.deleteRepository(owner, repo)
        .onSuccess { statusMessage.value = "Deleted $owner/$repo" }
        .onFailure { errorMessage.value = it.message ?: "Failed to delete repository" }
      isLoading.value = false
    }
  }

  fun toggleStar(fullName: String) {
    viewModelScope.launch {
      repository.toggleStar(fullName)
        .onSuccess { starred ->
          statusMessage.value = if (starred) "Starred $fullName" else "Unstarred $fullName"
        }
        .onFailure { errorMessage.value = it.message ?: "Could not update star" }
    }
  }

  fun togglePinForWidget(fullName: String) {
    viewModelScope.launch {
      val pinned = repository.togglePinRepoForWidget(fullName)
      statusMessage.value = if (pinned) "Pinned $fullName to widget" else "Unpinned $fullName"
    }
  }

  fun importZipToNewRepository(
    zipUri: Uri,
    repoName: String,
    description: String,
    isPrivate: Boolean,
    commitMessage: String,
    onSuccess: (String) -> Unit = {},
  ) {
    val transferId = TransferForegroundService.startImportZipToNewRepo(
      context = getApplication(),
      zipUri = zipUri,
      repoName = repoName,
      description = description,
      isPrivate = isPrivate,
      commitMessage = commitMessage,
    )
    pendingZipImportCallbacks[transferId] = onSuccess
  }

  fun importZipIntoExistingRepo(
    zipUri: Uri,
    owner: String,
    repo: String,
    branch: String,
    commitMessage: String,
  ) {
    TransferForegroundService.startImportZipToExistingRepo(
      context = getApplication(),
      zipUri = zipUri,
      owner = owner,
      repo = repo,
      branch = branch,
      commitMessage = commitMessage,
    )
  }

  fun exportRepoZipToUri(owner: String, repo: String, branch: String, uri: Uri) {
    TransferForegroundService.startExportRepoZip(
      context = getApplication(),
      owner = owner,
      repo = repo,
      branch = branch,
      destUri = uri,
      fromDetailScreen = false,
    )
  }

  fun exportPortfolioBackup(uri: Uri) {
    TransferForegroundService.startExportPortfolioJson(
      context = getApplication(),
      destUri = uri,
    )
  }

  fun importPortfolioBackup(uri: Uri) {
    TransferForegroundService.startImportPortfolioJson(
      context = getApplication(),
      srcUri = uri,
    )
  }

  fun dismissTransferBanner(id: String? = null) {
    TransferProgressBus.dismiss(id)
  }

  fun stopBackgroundTask(transfer: ActiveTransferStatus) {
    if (transfer.actionKind == TransferActionKind.MONITOR_APK_BUILD) {
      val owner = transfer.sourceDestination.owner ?: transfer.completionDestination.owner
      val repo = transfer.sourceDestination.repo ?: transfer.completionDestination.repo
      if (!owner.isNullOrBlank() && !repo.isNullOrBlank()) {
        TransferForegroundService.stopMonitorApkBuild(getApplication(), owner, repo, transfer.id)
      }
    }
  }

  fun setTransferBubbleHidden(hidden: Boolean) {
    TransferProgressBus.setBubbleHidden(hidden)
  }

  fun setThemePreference(theme: ThemePreference) {
    viewModelScope.launch { repository.setThemePreference(theme) }
  }

  fun setUseDynamicColor(enabled: Boolean) {
    viewModelScope.launch { repository.setUseDynamicColor(enabled) }
  }

  fun setThemeSeedColor(argb: Int) {
    viewModelScope.launch {
      repository.setThemeSeedColor(argb)
      statusMessage.value = "Updated theme color"
    }
  }

  fun setSyncInterval(seconds: Int) {
    viewModelScope.launch {
      repository.setSyncIntervalSeconds(seconds)
      statusMessage.value = if (seconds == 0) "Manual sync mode enabled" else "Real-time sync every ${seconds}s"
    }
  }

  fun setDirectDeleteEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setDirectDeleteEnabled(enabled)
      statusMessage.value = if (enabled) {
        "Quick Delete Confirm enabled (1-tap confirmation dialog)"
      } else {
        "Safe Delete Confirm enabled (requires typing repo name)"
      }
    }
  }

  fun setDirectHomeOnLaunch(enabled: Boolean) {
    viewModelScope.launch {
      repository.setDirectHomeOnLaunch(enabled)
      statusMessage.value = if (enabled) {
        "Direct Home launch enabled when API/Token is saved"
      } else {
        "API setup check enabled on app launch"
      }
    }
  }

  fun refreshOfflineCacheSummary() {
    viewModelScope.launch {
      offlineCacheSummary.value = repository.computeOfflineCacheSummary()
    }
  }

  fun refreshSettingsDashboard() {
    refreshOfflineCacheSummary()
    refreshEcosystemData()
    syncNow()
  }

  fun deleteOfflineCacheForRepo(fullName: String) {
    viewModelScope.launch {
      repository.deleteOfflineCacheForRepo(fullName)
      offlineCacheSummary.value = repository.computeOfflineCacheSummary()
      statusMessage.value = "Removed offline cache for $fullName"
    }
  }

  fun clearOfflineContentCache() {
    viewModelScope.launch {
      repository.clearOfflineContentCache()
      offlineCacheSummary.value = repository.computeOfflineCacheSummary()
      statusMessage.value = "Cleared offline repository, file & gist caches"
    }
  }

  fun refreshReadyInstallApks() {
    viewModelScope.launch(Dispatchers.IO) {
      val files = ApkInstallerHelper.listAllLocalApks(getApplication())
      val knownRepos = uiState.value.repos.map { it.ownerLogin to it.name }
      val items = files.asSequence()
        .filter { file -> dismissedReadyApkKeys[file.absolutePath] != file.lastModified() }
        .take(6)
        .map { file ->
          val info = AndroidApkMetadataReader.inspectApkFile(getApplication(), file)
          val hint = repoByApkPath[file.absolutePath]
            ?: ApkBuildFilterHelper.parseRepoHintFromApkFileName(file.name, knownRepos)
          val cleanName = ApkBuildFilterHelper.cleanApkDisplayFileName(file.name)
          ReadyApkItem(
            file = file,
            fileName = cleanName,
            appLabel = info?.appLabel?.takeIf { it.isNotBlank() }
              ?: hint?.second
              ?: cleanName.removeSuffix(".apk"),
            packageName = info?.packageName.orEmpty(),
            versionName = info?.versionName.orEmpty(),
            sizeBytes = file.length(),
            owner = hint?.first,
            repo = hint?.second,
            updatedAtMs = file.lastModified(),
          )
        }
        .toList()
      readyInstallApks.value = items
    }
  }

  fun dismissReadyApk(item: ReadyApkItem) {
    dismissedReadyApkKeys[item.file.absolutePath] = item.file.lastModified()
    readyInstallApks.update { list ->
      list.filterNot { it.file.absolutePath == item.file.absolutePath }
    }
  }

  fun clearDiskTempAndApkCache() {
    viewModelScope.launch {
      repository.clearDiskTempAndApkCache()
      offlineCacheSummary.value = repository.computeOfflineCacheSummary()
      refreshReadyInstallApks()
      statusMessage.value = "Cleared downloaded APKs & temp cache"
    }
  }

  fun resetAllCache() {
    viewModelScope.launch {
      repository.resetAllOfflineAndAppCache()
      offlineCacheSummary.value = repository.computeOfflineCacheSummary()
      refreshReadyInstallApks()
      statusMessage.value = "All app cache reset"
    }
  }

  fun refreshEcosystemData(sessionOverride: UserSessionPrefs? = null) {
    val session = sessionOverride ?: uiState.value.session
    if (session.authMode == AuthMode.NONE || session.userLogin.isBlank()) return
    val isToken = session.authMode == AuthMode.TOKEN
    viewModelScope.launch {
      ecosystemState.update { it.copy(isLoadingEcosystem = true) }
      coroutineScope {
        val notifJob = if (isToken) async { ecosystemRepository.fetchNotifications().getOrDefault(emptyList()) } else null
        val gistsJob = async { ecosystemRepository.fetchGists(session.userLogin, isToken).getOrDefault(emptyList()) }
        val eventsJob = async { ecosystemRepository.fetchUserEvents(session.userLogin).getOrDefault(emptyList()) }
        val orgsJob = async { ecosystemRepository.fetchOrgs(session.userLogin, isToken).getOrDefault(emptyList()) }

        val notifs = notifJob?.await().orEmpty()
        val gists = gistsJob.await()
        val events = eventsJob.await()
        val orgs = orgsJob.await()
        val quota = repository.lastRateLimit

        ecosystemState.update {
          it.copy(
            notifications = notifs,
            gists = gists,
            userEvents = events,
            orgs = orgs,
            isLoadingEcosystem = false,
            rateLimitRemaining = quota.remaining,
            rateLimitLimit = quota.limit,
          )
        }
      }
    }
  }

  fun markNotificationRead(threadId: String) {
    viewModelScope.launch {
      ecosystemRepository.markNotificationRead(threadId)
        .onSuccess {
          ecosystemState.update { state ->
            state.copy(notifications = state.notifications.map { if (it.id == threadId) it.copy(unread = false) else it })
          }
        }
        .onFailure { errorMessage.value = it.message ?: "Failed to mark read" }
    }
  }

  fun markAllNotificationsRead() {
    viewModelScope.launch {
      ecosystemRepository.markAllNotificationsRead()
        .onSuccess {
          ecosystemState.update { state ->
            state.copy(notifications = state.notifications.map { it.copy(unread = false) })
          }
          statusMessage.value = "All notifications marked read"
        }
        .onFailure { errorMessage.value = it.message ?: "Failed to clear notifications" }
    }
  }

  fun loadGistDetail(gistId: String, onLoaded: (GistDto) -> Unit) {
    viewModelScope.launch {
      isLoading.value = true
      ecosystemState.update { it.copy(gistErrorMessage = null) }
      ecosystemRepository.fetchGistDetail(gistId)
        .onSuccess { onLoaded(it) }
        .onFailure { err ->
          val msg = err.message ?: "Failed to load gist"
          ecosystemState.update { it.copy(gistErrorMessage = msg) }
          errorMessage.value = msg
        }
      isLoading.value = false
    }
  }

  fun createGist(description: String, files: Map<String, String>, isPublic: Boolean) {
    viewModelScope.launch {
      isLoading.value = true
      ecosystemState.update { it.copy(gistErrorMessage = null, gistStatusMessage = null) }
      ecosystemRepository.createGist(description, files, isPublic)
        .onSuccess { created ->
          val primary = files.keys.firstOrNull().orEmpty()
          ecosystemState.update {
            it.copy(
              gists = listOf(created) + it.gists,
              gistStatusMessage = "Created gist $primary",
            )
          }
          statusMessage.value = "Created gist $primary"
        }
        .onFailure { err ->
          val msg = err.message ?: "Failed to create gist"
          ecosystemState.update { it.copy(gistErrorMessage = msg) }
          errorMessage.value = msg
        }
      isLoading.value = false
    }
  }

  fun updateGist(
    gistId: String,
    description: String,
    originalFiles: Set<String>,
    updatedFiles: Map<String, String>,
  ) {
    viewModelScope.launch {
      isLoading.value = true
      ecosystemState.update { it.copy(gistErrorMessage = null, gistStatusMessage = null) }
      ecosystemRepository.updateGist(gistId, description, originalFiles, updatedFiles)
        .onSuccess { updated ->
          val primary = updatedFiles.keys.firstOrNull().orEmpty()
          ecosystemState.update { state ->
            state.copy(
              gists = state.gists.map { if (it.id == gistId) updated else it },
              gistStatusMessage = "Updated gist $primary",
            )
          }
          statusMessage.value = "Updated gist $primary"
        }
        .onFailure { err ->
          val msg = err.message ?: "Failed to update gist"
          ecosystemState.update { it.copy(gistErrorMessage = msg) }
          errorMessage.value = msg
        }
      isLoading.value = false
    }
  }

  fun deleteGist(gistId: String) {
    viewModelScope.launch {
      isLoading.value = true
      ecosystemState.update { it.copy(gistErrorMessage = null, gistStatusMessage = null) }
      ecosystemRepository.deleteGist(gistId)
        .onSuccess {
          ecosystemState.update { state ->
            state.copy(
              gists = state.gists.filterNot { it.id == gistId },
              gistStatusMessage = "Gist deleted",
            )
          }
          statusMessage.value = "Gist deleted"
        }
        .onFailure { err ->
          val msg = err.message ?: "Failed to delete gist"
          ecosystemState.update { it.copy(gistErrorMessage = msg) }
          errorMessage.value = msg
        }
      isLoading.value = false
    }
  }

  fun searchGlobalGitHub(query: String) {
    viewModelScope.launch {
      ecosystemState.update { it.copy(isSearchingGlobal = true) }
      ecosystemRepository.searchGlobalRepositories(query)
        .onSuccess { results ->
          val quota = repository.lastRateLimit
          ecosystemState.update {
            it.copy(
              globalSearchResults = results,
              isSearchingGlobal = false,
              rateLimitRemaining = quota.remaining,
              rateLimitLimit = quota.limit,
            )
          }
        }
        .onFailure { err ->
          ecosystemState.update { it.copy(isSearchingGlobal = false) }
          errorMessage.value = err.message ?: "Global search failed"
        }
    }
  }

  fun forkGlobalRepo(
    owner: String,
    repo: String,
    onForked: (forkedOwner: String, forkedRepo: String) -> Unit = { _, _ -> },
  ) {
    viewModelScope.launch {
      isLoading.value = true
      repository.forkRepository(owner, repo)
        .onSuccess { forked ->
          statusMessage.value = "Forked to ${forked.fullName}"
          onForked(forked.ownerLogin, forked.name)
        }
        .onFailure { errorMessage.value = it.message ?: "Fork failed" }
      isLoading.value = false
    }
  }

  fun clearWebDeployState() {
    webDeployClearedByUser = true
    activeWebDeployTransferId = null
    webDeployState.value = WebDeployUiState()
  }

  fun checkGitHubPages(owner: String, repo: String) {
    if (owner.isBlank() || repo.isBlank()) return
    if (webDeployState.value.isDeploying) return
    viewModelScope.launch {
      webDeployState.update { it.copy(isCheckingPages = true, errorMessage = null) }
      ecosystemRepository.fetchGitHubPages(owner, repo)
        .onSuccess { pages ->
          if (webDeployState.value.isDeploying) return@onSuccess
          val url = pages?.htmlUrl ?: pages?.url?.ifBlank { null }
          webDeployState.update {
            it.copy(
              isCheckingPages = false,
              activePages = pages,
              deployedUrl = url,
              statusMessage = if (pages != null) "Pages active (${pages.status ?: "built"})" else "GitHub Pages not enabled yet",
            )
          }
        }
        .onFailure { err ->
          if (webDeployState.value.isDeploying) return@onFailure
          webDeployState.update {
            it.copy(
              isCheckingPages = false,
              errorMessage = err.message ?: "Could not inspect Pages status",
            )
          }
        }
    }
  }

  fun makeRepoPublicAndDeployPages(owner: String, repo: String, branch: String, path: String) {
    webDeployClearedByUser = false
    webDeployState.update { it.copy(isDeploying = true, errorMessage = null, statusMessage = "Making $owner/$repo public...") }
    activeWebDeployTransferId = TransferForegroundService.startDeployExistingPages(
      context = getApplication(),
      owner = owner,
      repo = repo,
      branch = branch,
      path = path,
      makePublicFirst = true,
    )
  }

  fun deployExistingRepoToPages(owner: String, repo: String, branch: String, path: String) {
    webDeployClearedByUser = false
    webDeployState.update { it.copy(isDeploying = true, errorMessage = null, statusMessage = "Enabling GitHub Pages...") }
    activeWebDeployTransferId = TransferForegroundService.startDeployExistingPages(
      context = getApplication(),
      owner = owner,
      repo = repo,
      branch = branch,
      path = path,
      makePublicFirst = false,
    )
  }

  fun deployWebsiteZipToPages(
    zipUri: Uri,
    repoName: String,
    description: String,
    branch: String = "main",
  ) {
    val cleanName = repoName.trim().replace(" ", "-")
    if (cleanName.isEmpty()) {
      webDeployState.update { it.copy(errorMessage = "Enter a repository name for your website.") }
      return
    }
    webDeployClearedByUser = false
    webDeployState.update { it.copy(isDeploying = true, errorMessage = null, statusMessage = "Uploading website ZIP...") }
    activeWebDeployTransferId = TransferForegroundService.startDeployWebsiteZip(
      context = getApplication(),
      zipUri = zipUri,
      repoName = cleanName,
      description = description,
      branch = branch,
    )
  }

  fun deployHtmlToPages(
    existingOwner: String?,
    existingRepo: String?,
    newRepoName: String,
    branch: String,
    fileName: String,
    htmlContent: String,
  ) {
    val cleanFileName = fileName.trim().trimStart('/').ifBlank { "index.html" }
    if (htmlContent.isBlank()) {
      webDeployState.update { it.copy(errorMessage = "HTML content cannot be empty.") }
      return
    }
    if (existingOwner.isNullOrBlank() || existingRepo.isNullOrBlank()) {
      if (newRepoName.trim().replace(" ", "-").isBlank()) {
        webDeployState.update { it.copy(errorMessage = "Select a repo or enter a new public repo name.") }
        return
      }
    }
    webDeployClearedByUser = false
    webDeployState.update { it.copy(isDeploying = true, errorMessage = null, statusMessage = "Deploying $cleanFileName...") }
    activeWebDeployTransferId = TransferForegroundService.startDeployHtmlPages(
      context = getApplication(),
      existingOwner = existingOwner,
      existingRepo = existingRepo,
      newRepoName = newRepoName,
      branch = branch,
      fileName = cleanFileName,
      htmlContent = htmlContent,
    )
  }

  fun readHtmlFromUri(uri: Uri, onLoaded: (String) -> Unit) {
    viewModelScope.launch {
      ecosystemRepository.readTextFromUri(uri)
        .onSuccess { onLoaded(it) }
        .onFailure { err ->
          webDeployState.update { it.copy(errorMessage = err.message ?: "Could not read HTML file") }
        }
    }
  }

  fun disableGitHubPages(owner: String, repo: String) {
    viewModelScope.launch {
      webDeployState.update { it.copy(isDeploying = true, errorMessage = null) }
      ecosystemRepository.disableGitHubPages(owner, repo)
        .onSuccess {
          webDeployState.update {
            it.copy(
              isDeploying = false,
              activePages = null,
              deployedUrl = null,
              statusMessage = "GitHub Pages unpublished for $owner/$repo",
            )
          }
        }
        .onFailure { err ->
          webDeployState.update {
            it.copy(isDeploying = false, errorMessage = err.message ?: "Failed to disable Pages")
          }
        }
    }
  }

  fun clearAccessCenterMessages() {
    _accessCenterState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  fun loadAccessCenterData(packageType: String = _accessCenterState.value.selectedPackageType) {
    val session = uiState.value.session
    if (session.authMode != AuthMode.TOKEN) return
    viewModelScope.launch {
      _accessCenterState.update {
        it.copy(
          isLoading = true,
          selectedPackageType = packageType,
          errorMessage = null,
        )
      }
      coroutineScope {
        val emailsJob = async { accessRepository.fetchUserEmails() }
        val sshJob = async { accessRepository.fetchSshKeys() }
        val signingJob = async { accessRepository.fetchSshSigningKeys() }
        val gpgJob = async { accessRepository.fetchGpgKeys() }
        val codespacesJob = async { accessRepository.fetchCodespaces() }
        val packagesJob = async { accessRepository.fetchPackages(packageType) }

        val warnings = linkedMapOf<String, String>()
        val emailsRes = emailsJob.await()
        val sshRes = sshJob.await()
        val signingRes = signingJob.await()
        val gpgRes = gpgJob.await()
        val codespacesRes = codespacesJob.await()
        val packagesRes = packagesJob.await()

        emailsRes.exceptionOrNull()?.message?.let { warnings["emails"] = it }
        sshRes.exceptionOrNull()?.message?.let { warnings["ssh"] = it }
        signingRes.exceptionOrNull()?.message?.let { warnings["signing"] = it }
        gpgRes.exceptionOrNull()?.message?.let { warnings["gpg"] = it }
        codespacesRes.exceptionOrNull()?.message?.let { warnings["codespaces"] = it }
        packagesRes.exceptionOrNull()?.message?.let { warnings["packages"] = it }

        _accessCenterState.update {
          it.copy(
            isLoading = false,
            emails = emailsRes.getOrDefault(emptyList()),
            sshKeys = sshRes.getOrDefault(emptyList()),
            sshSigningKeys = signingRes.getOrDefault(emptyList()),
            gpgKeys = gpgRes.getOrDefault(emptyList()),
            codespaces = codespacesRes.getOrDefault(emptyList()),
            packages = packagesRes.getOrDefault(emptyList()),
            sectionWarnings = warnings,
          )
        }
      }
    }
  }

  fun loadPackagesByType(packageType: String) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, selectedPackageType = packageType) }
      accessRepository.fetchPackages(packageType)
        .onSuccess { list ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              packages = list,
              sectionWarnings = it.sectionWarnings - "packages",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              packages = emptyList(),
              sectionWarnings = it.sectionWarnings + ("packages" to (err.message ?: "Packages unavailable")),
            )
          }
        }
    }
  }

  fun deletePackage(packageType: String, packageName: String) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.deletePackage(packageType, packageName)
        .onSuccess {
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              packages = it.packages.filterNot { pkg -> pkg.name == packageName && pkg.packageType == packageType },
              statusMessage = "Deleted package $packageName",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Delete package failed") }
        }
    }
  }

  fun addSshKey(title: String, key: String) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.addSshKey(title, key)
        .onSuccess { created ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              sshKeys = listOf(created) + it.sshKeys,
              statusMessage = "Added SSH key '${created.title}'",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to add SSH key") }
        }
    }
  }

  fun deleteSshKey(keyId: Long) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.deleteSshKey(keyId)
        .onSuccess {
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              sshKeys = it.sshKeys.filterNot { k -> k.id == keyId },
              statusMessage = "Deleted SSH key",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to delete SSH key") }
        }
    }
  }

  fun addSshSigningKey(title: String, key: String) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.addSshSigningKey(title, key)
        .onSuccess { created ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              sshSigningKeys = listOf(created) + it.sshSigningKeys,
              statusMessage = "Added signing key '${created.title}'",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to add signing key") }
        }
    }
  }

  fun deleteSshSigningKey(keyId: Long) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.deleteSshSigningKey(keyId)
        .onSuccess {
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              sshSigningKeys = it.sshSigningKeys.filterNot { k -> k.id == keyId },
              statusMessage = "Deleted signing key",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to delete signing key") }
        }
    }
  }

  fun deleteGpgKey(gpgKeyId: Long) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.deleteGpgKey(gpgKeyId)
        .onSuccess {
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              gpgKeys = it.gpgKeys.filterNot { k -> k.id == gpgKeyId },
              statusMessage = "Deleted GPG key",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to delete GPG key") }
        }
    }
  }

  fun startCodespace(name: String) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.startCodespace(name)
        .onSuccess { updated ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              codespaces = it.codespaces.map { cs -> if (cs.name == name) updated else cs },
              statusMessage = "Codespace '${updated.displayName ?: updated.name}' starting",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to start codespace") }
        }
    }
  }

  fun stopCodespace(name: String) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, errorMessage = null) }
      accessRepository.stopCodespace(name)
        .onSuccess { updated ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              codespaces = it.codespaces.map { cs -> if (cs.name == name) updated else cs },
              statusMessage = "Codespace '${updated.displayName ?: updated.name}' stopped",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to stop codespace") }
        }
    }
  }

  fun loadOrgRepos(orgLogin: String) {
    viewModelScope.launch {
      _accessCenterState.update { it.copy(isBusy = true, selectedOrgName = orgLogin, errorMessage = null) }
      accessRepository.fetchOrgRepos(orgLogin)
        .onSuccess { list ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              orgRepos = list,
              sectionWarnings = it.sectionWarnings - "org_repos",
            )
          }
        }
        .onFailure { err ->
          _accessCenterState.update {
            it.copy(
              isBusy = false,
              orgRepos = emptyList(),
              sectionWarnings = it.sectionWarnings + ("org_repos" to (err.message ?: "Org repos unavailable")),
            )
          }
        }
    }
  }

  private data class FilterAndNetworkBundle(
    val query: String,
    val filter: RepoFilter,
    val sort: RepoSort,
    val offlineKeys: Set<String>,
    val isOnline: Boolean,
  )

  private data class BusyUiBundle(
    val isLoading: Boolean,
    val isSyncing: Boolean,
    val isAddingAccount: Boolean,
    val oauthPrompt: OAuthDevicePrompt?,
    val statusMessage: String?,
    val errorMessage: String?,
    val ecosystem: EcosystemUiState,
    val isHydratingSession: Boolean,
    val activeTransfers: List<ActiveTransferStatus>,
    val activeTransfer: ActiveTransferStatus?,
    val isBubbleHidden: Boolean,
    val webDeploy: WebDeployUiState,
    val offlineCacheSummary: OfflineCacheSummary,
    val readyInstallApks: List<ReadyApkItem>,
  )
}
