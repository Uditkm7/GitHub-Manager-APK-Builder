package com.jhdev.github.sync

import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.PagesDto
import com.jhdev.github.data.remote.WorkflowRunDto
import com.jhdev.github.util.CloudBuildTelemetry
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TransferDirection {
  IMPORT,
  EXPORT,
}

enum class TransferActionKind {
  IMPORT_ZIP_NEW_REPO,
  IMPORT_ZIP_EXISTING,
  EXPORT_REPO_ZIP,
  SHARE_REPO_ZIP,
  EXPORT_PORTFOLIO_JSON,
  IMPORT_PORTFOLIO_JSON,
  DOWNLOAD_ARTIFACT_APK,
  DOWNLOAD_RELEASE_APK,
  SAVE_LOCAL_APK,
  MONITOR_APK_BUILD,
  SAVE_REPO_OFFLINE,
  WEB_DEPLOY_EXISTING,
  WEB_DEPLOY_ZIP,
  WEB_DEPLOY_HTML,
  GENERIC,
}

data class TransferDestination(
  val targetTab: Int = 1, // 0 = Projects, 1 = Transfer, 2 = Profile/Settings
  val owner: String? = null,
  val repo: String? = null,
  val detailTab: Int = 0, // 1 = Code, 4 = APK & CI, 5 = Releases, 6 = Settings
)

data class ActiveTransferStatus(
  val id: String,
  val title: String,
  val stageDetail: String,
  val progressPercent: Int,
  val direction: TransferDirection,
  val isRunning: Boolean,
  val isSuccess: Boolean? = null,
  val sourceDestination: TransferDestination,
  val completionDestination: TransferDestination,
  val actionKind: TransferActionKind = TransferActionKind.GENERIC,
  val actionKey: String = "",
  val apkFilePath: String? = null,
  val shareFilePath: String? = null,
  val deployedUrl: String? = null,
  val deployedPages: PagesDto? = null,
  val completionNotifId: Int = 4002,
  val startedAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class ActionsPollSnapshot(
  val owner: String,
  val repo: String,
  val runs: List<WorkflowRunDto>,
  val artifacts: List<ArtifactDto>,
  val runArtifactsMap: Map<Long, List<ArtifactDto>>,
  val latestTelemetry: CloudBuildTelemetry? = null,
)

object TransferProgressBus {
  private val lock = Any()
  private val transfersMap = LinkedHashMap<String, ActiveTransferStatus>()
  private val telemetryMap = LinkedHashMap<String, CloudBuildTelemetry>()

  private val _activeTransfers = MutableStateFlow<List<ActiveTransferStatus>>(emptyList())
  val activeTransfers: StateFlow<List<ActiveTransferStatus>> = _activeTransfers.asStateFlow()

  private val _activeTransfer = MutableStateFlow<ActiveTransferStatus?>(null)
  val activeTransfer: StateFlow<ActiveTransferStatus?> = _activeTransfer.asStateFlow()

  private val _isBubbleHidden = MutableStateFlow(false)
  val isBubbleHidden: StateFlow<Boolean> = _isBubbleHidden.asStateFlow()

  private val _repoTelemetryMap = MutableStateFlow<Map<String, CloudBuildTelemetry>>(emptyMap())
  val repoTelemetryMap: StateFlow<Map<String, CloudBuildTelemetry>> = _repoTelemetryMap.asStateFlow()

  private val _actionsUpdates = MutableSharedFlow<ActionsPollSnapshot>(extraBufferCapacity = 16)
  val actionsUpdates: SharedFlow<ActionsPollSnapshot> = _actionsUpdates.asSharedFlow()

  fun start(status: ActiveTransferStatus) {
    synchronized(lock) {
      transfersMap[status.id] = status.copy(updatedAtMs = System.currentTimeMillis())
      _isBubbleHidden.value = false
      publishLocked()
    }
  }

  fun setBubbleHidden(hidden: Boolean) {
    _isBubbleHidden.value = hidden
  }

  fun getById(id: String): ActiveTransferStatus? = synchronized(lock) {
    transfersMap[id]
  }

  fun findRunningByActionKey(actionKey: String): ActiveTransferStatus? = synchronized(lock) {
    if (actionKey.isBlank()) return@synchronized null
    transfersMap.values.lastOrNull { it.isRunning && it.actionKey == actionKey }
  }

  fun updateProgress(
    id: String,
    percent: Int,
    stageDetail: String,
    deployedUrl: String? = null,
  ) {
    synchronized(lock) {
      val current = transfersMap[id] ?: return
      transfersMap[id] = current.copy(
        progressPercent = percent.coerceIn(0, 100),
        stageDetail = stageDetail,
        isRunning = true,
        deployedUrl = deployedUrl ?: current.deployedUrl,
        updatedAtMs = System.currentTimeMillis(),
      )
      publishLocked()
    }
  }

  fun emitActionsSnapshot(snapshot: ActionsPollSnapshot) {
    snapshot.latestTelemetry?.let { telemetry ->
      synchronized(lock) {
        telemetryMap["${snapshot.owner}/${snapshot.repo}"] = telemetry
        _repoTelemetryMap.value = telemetryMap.toMap()
      }
    }
    _actionsUpdates.tryEmit(snapshot)
  }

  fun complete(
    id: String,
    success: Boolean,
    finalMessage: String,
    completionDestination: TransferDestination? = null,
    apkFilePath: String? = null,
    shareFilePath: String? = null,
    deployedUrl: String? = null,
    deployedPages: PagesDto? = null,
    completionNotifId: Int? = null,
  ) {
    synchronized(lock) {
      val current = transfersMap[id] ?: return
      transfersMap[id] = current.copy(
        progressPercent = if (success) 100 else current.progressPercent,
        stageDetail = finalMessage,
        isRunning = false,
        isSuccess = success,
        completionDestination = completionDestination ?: current.completionDestination,
        apkFilePath = apkFilePath ?: current.apkFilePath,
        shareFilePath = shareFilePath ?: current.shareFilePath,
        deployedUrl = deployedUrl ?: current.deployedUrl,
        deployedPages = deployedPages ?: current.deployedPages,
        completionNotifId = completionNotifId ?: current.completionNotifId,
        updatedAtMs = System.currentTimeMillis(),
      )
      publishLocked()
    }
  }

  fun dismiss(id: String? = null) {
    synchronized(lock) {
      if (id != null) {
        transfersMap.remove(id)
      } else {
        val currentPrimary = _activeTransfer.value
        if (currentPrimary != null && !currentPrimary.isRunning) {
          transfersMap.remove(currentPrimary.id)
        }
        transfersMap.entries.removeAll { !it.value.isRunning }
      }
      if (transfersMap.isEmpty()) {
        _isBubbleHidden.value = false
      }
      publishLocked()
    }
  }

  private fun publishLocked() {
    val all = transfersMap.values.toList()
    _activeTransfers.value = all
    _activeTransfer.value = all.lastOrNull { it.isRunning } ?: all.lastOrNull()
  }
}
