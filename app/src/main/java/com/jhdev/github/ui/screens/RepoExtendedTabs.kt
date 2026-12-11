package com.jhdev.github.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.ReleaseAssetDto
import com.jhdev.github.data.remote.ReleaseDto
import com.jhdev.github.data.remote.WorkflowDto
import com.jhdev.github.data.remote.WorkflowRunDto
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.ui.components.ExpandableTextBlock
import com.jhdev.github.ui.components.LiveCloudBuilderCard
import com.jhdev.github.ui.components.RepoAppIdentityCard
import com.jhdev.github.ui.components.formatIsoDateShort
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.WarningAmberColor
import com.jhdev.github.util.AndroidRepoProjectInfo
import com.jhdev.github.util.ApkBuildFilterHelper
import com.jhdev.github.util.ApkDetailedInfo
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.CloudBuildTelemetry
import java.io.File

@Composable
fun RepoActionsTab(
  selectedBranch: String,
  workflows: List<WorkflowDto>,
  workflowRuns: List<WorkflowRunDto>,
  repoArtifacts: List<ArtifactDto>,
  runArtifactsMap: Map<Long, List<ArtifactDto>>,
  localApkFiles: List<File>,
  pendingInstallApkFile: File?,
  localApkDetailsMap: Map<String, ApkDetailedInfo> = emptyMap(),
  activeRepoBuilds: List<ActiveTransferStatus> = emptyList(),
  liveTelemetry: CloudBuildTelemetry? = null,
  isLoadingTelemetry: Boolean = false,
  androidProjectInfo: AndroidRepoProjectInfo? = null,
  isLoadingAndroidInfo: Boolean = false,
  apkWorkflowHasPushTrigger: Boolean = false,
  canEdit: Boolean,
  isBusyAction: Boolean,
  isPollingApkBuild: Boolean,
  isDownloadingApk: Boolean,
  apkDownloadProgress: Int,
  apkDownloadLabel: String,
  onSetupAndBuildApk: (triggerImmediately: Boolean) -> Unit,
  onTriggerApkBuild: (Long?) -> Unit,
  onStopPolling: (String?) -> Unit,
  onRefreshActions: () -> Unit,
  onLoadRunArtifacts: (Long) -> Unit,
  onInstallArtifactApk: (ArtifactDto) -> Unit,
  onSaveArtifactApk: (ArtifactDto) -> Unit,
  onInstallLocalApk: (File) -> Unit,
  onSaveLocalApk: (File) -> Unit,
  onRerunWorkflow: (Long) -> Unit,
  onInspectRunError: (WorkflowRunDto) -> Unit = {},
  onSelectRunTelemetry: (WorkflowRunDto) -> Unit = {},
  onRefreshIdentity: () -> Unit = {},
  onOpenIdentityEditor: () -> Unit = {},
) {
  val latestApkInfo = pendingInstallApkFile?.let { localApkDetailsMap[it.absolutePath] }
    ?: localApkFiles.firstOrNull()?.let { localApkDetailsMap[it.absolutePath] }

  var runsExpanded by remember { mutableStateOf(true) }
  var showAllRuns by remember { mutableStateOf(false) }

  val nonPagesRuns = remember(workflowRuns) {
    workflowRuns.filterNot { ApkBuildFilterHelper.isPagesWorkflowRun(it) }
  }
  val displayedRuns = remember(workflowRuns, nonPagesRuns, showAllRuns) {
    if (showAllRuns || nonPagesRuns.isEmpty()) workflowRuns else nonPagesRuns
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    RepoAppIdentityCard(
      projectInfo = androidProjectInfo,
      latestApkInfo = latestApkInfo,
      isLoading = isLoadingAndroidInfo,
      canEditRepo = canEdit,
      onRefresh = onRefreshIdentity,
      onOpenEditor = onOpenIdentityEditor,
    )

    ApkBuildStudioSection(
      selectedBranch = selectedBranch,
      workflows = workflows,
      repoArtifacts = repoArtifacts,
      localApkFiles = localApkFiles,
      pendingInstallApkFile = pendingInstallApkFile,
      localApkDetailsMap = localApkDetailsMap,
      activeRepoBuilds = activeRepoBuilds,
      apkWorkflowHasPushTrigger = apkWorkflowHasPushTrigger,
      canEdit = canEdit,
      isBusyAction = isBusyAction,
      isPollingApkBuild = isPollingApkBuild,
      isDownloadingApk = isDownloadingApk,
      apkDownloadProgress = apkDownloadProgress,
      apkDownloadLabel = apkDownloadLabel,
      onSetupAndBuildApk = onSetupAndBuildApk,
      onTriggerApkBuild = onTriggerApkBuild,
      onStopPolling = onStopPolling,
      onRefreshActions = onRefreshActions,
      onInstallArtifactApk = onInstallArtifactApk,
      onSaveArtifactApk = onSaveArtifactApk,
      onInstallLocalApk = onInstallLocalApk,
      onSaveLocalApk = onSaveLocalApk,
    )

    if (liveTelemetry != null) {
      val selectedRunApk = ApkBuildFilterHelper.findMatchingLocalApkForRun(
        artifactId = liveTelemetry.apkArtifactId,
        statusBadge = liveTelemetry.statusBadge,
        localApkFiles = localApkFiles,
        pendingInstallApkFile = pendingInstallApkFile,
      )
      val selectedRunApkInfo = selectedRunApk?.let { localApkDetailsMap[it.absolutePath] }
      LiveCloudBuilderCard(
        telemetry = liveTelemetry,
        appDisplayName = androidProjectInfo?.appName?.ifBlank { null }
          ?: selectedRunApkInfo?.appLabel?.ifBlank { null }
          ?: liveTelemetry.workflowTitle,
        pendingApkFile = selectedRunApk,
        apkDetailedInfo = selectedRunApkInfo,
        isLoadingTelemetry = isLoadingTelemetry,
        onInstallApk = onInstallLocalApk,
        onRefresh = {
          val matchingRun = workflowRuns.firstOrNull { it.id == liveTelemetry.runId }
            ?: workflowRuns.firstOrNull()
          if (matchingRun != null) {
            onSelectRunTelemetry(matchingRun)
          } else {
            onRefreshActions()
          }
        },
      )
    }

    CollapsibleSectionHeader(
      title = "Workflow Runs (${displayedRuns.size})",
      expanded = runsExpanded,
      onToggle = { runsExpanded = !runsExpanded },
      trailingContent = if (workflowRuns.size > nonPagesRuns.size && nonPagesRuns.isNotEmpty()) {
        {
          Surface(
            shape = RoundedCornerShape(50),
            color = if (showAllRuns) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            onClick = { showAllRuns = !showAllRuns },
          ) {
            Text(
              text = if (showAllRuns) "Showing All (${workflowRuns.size})" else "APK Runs Only",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      } else {
        null
      },
    )

    if (runsExpanded) {
      if (displayedRuns.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(18.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(30.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("No APK Workflow Runs Yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
              text = "Tap Build APK above whenever you want to compile an installable APK.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        displayedRuns.forEach { run ->
          val isSuccess = run.conclusion == "success"
          val isCancelled = run.conclusion == "cancelled"
          val isFailure = run.conclusion in setOf("failure", "timed_out", "action_required")
          val statusTint = when {
            isSuccess -> SyncActiveColor
            isCancelled -> WarningAmberColor
            isFailure -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.primary
          }
          val statusIcon = when {
            isSuccess -> Icons.Rounded.CheckCircle
            isCancelled -> Icons.Rounded.Cancel
            isFailure -> Icons.Rounded.ErrorOutline
            else -> Icons.Rounded.Schedule
          }
          val runArtifacts = runArtifactsMap[run.id].orEmpty()
            .filter { ApkBuildFilterHelper.isApkArtifact(it) }

          val isSelectedTelemetry = liveTelemetry?.runId == run.id
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isSelectedTelemetry) {
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
            } else {
              MaterialTheme.colorScheme.surfaceContainerLowest
            },
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .border(
                width = if (isSelectedTelemetry) 1.5.dp else 1.dp,
                color = if (isSelectedTelemetry) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp),
              )
              .clickable { onSelectRunTelemetry(run) },
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = statusTint.copy(alpha = 0.14f),
                  modifier = Modifier.size(34.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(statusIcon, contentDescription = null, tint = statusTint, modifier = Modifier.size(18.dp))
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = run.displayTitle ?: run.name ?: "Workflow #${run.runNumber}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${run.headBranch.orEmpty()} • ${run.event} • ${run.conclusion ?: run.status}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "#${run.runNumber} • ${formatIsoDateShort(run.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (canEdit) {
                  OutlinedButton(
                    onClick = { onRerunWorkflow(run.id) },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                      .height(32.dp)
                      .testTag("rerun_workflow_${run.id}"),
                  ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Re-run", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                  }
                }
              }

              if (runArtifacts.isNotEmpty()) {
                runArtifacts.forEach { artifact ->
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.FolderZip,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(15.dp),
                    )
                    Text(
                      text = "${artifact.name} (${ApkInstallerHelper.formatBytes(artifact.sizeInBytes)})",
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMonoFamily,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Button(
                      onClick = { onInstallArtifactApk(artifact) },
                      enabled = !isDownloadingApk && !artifact.expired,
                      shape = RoundedCornerShape(50),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier.height(30.dp),
                    ) {
                      Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(13.dp))
                      Spacer(modifier = Modifier.width(3.dp))
                      Text("Install", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                      onClick = { onSaveArtifactApk(artifact) },
                      enabled = !isDownloadingApk && !artifact.expired,
                      shape = RoundedCornerShape(50),
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                      modifier = Modifier.height(30.dp),
                    ) {
                      Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(13.dp))
                      Spacer(modifier = Modifier.width(3.dp))
                      Text(".apk", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              } else if (isSuccess && !ApkBuildFilterHelper.isPagesWorkflowRun(run)) {
                TextButton(
                  onClick = { onLoadRunArtifacts(run.id) },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                  modifier = Modifier.height(30.dp),
                ) {
                  Text("Check Run Artifacts for APK", style = MaterialTheme.typography.labelSmall)
                }
              } else if (isCancelled) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  TextButton(
                    onClick = { onInspectRunError(run) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                      .height(30.dp)
                      .testTag("inspect_run_error_${run.id}"),
                  ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Why Cancelled", style = MaterialTheme.typography.labelSmall)
                  }
                }
              } else if (isFailure) {
                FilledTonalButton(
                  onClick = { onInspectRunError(run) },
                  shape = RoundedCornerShape(50),
                  colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                  ),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier
                    .height(32.dp)
                    .testTag("inspect_run_error_${run.id}"),
                ) {
                  Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(5.dp))
                  Text("Copy Build Error & Logs", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun RepoReleasesTab(
  releases: List<ReleaseDto>,
  canEdit: Boolean,
  isDownloadingApk: Boolean = false,
  onCreateRelease: (tagName: String, title: String, notes: String, isPrerelease: Boolean) -> Unit,
  onDeleteRelease: (Long) -> Unit,
  onInstallReleaseApk: (ReleaseAssetDto) -> Unit = {},
  onSaveReleaseApk: (ReleaseAssetDto) -> Unit = {},
) {
  var showCreateReleaseDialog by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (canEdit) {
      Button(
        onClick = { showCreateReleaseDialog = true },
        shape = RoundedCornerShape(50),
        modifier = Modifier
          .fillMaxWidth()
          .height(44.dp)
          .testTag("create_release_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Publish New Release")
      }
    }

    if (releases.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(20.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.LocalOffer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text("No Releases Yet", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Create tagged releases with changelogs directly from your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      releases.forEach { rel ->
        val apkAssets = rel.assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Surface(
                  shape = RoundedCornerShape(50),
                  color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Text(
                    text = rel.tagName,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
                if (rel.prerelease) {
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                  ) {
                    Text(
                      text = "Pre-release",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
              if (canEdit) {
                IconButton(onClick = { onDeleteRelease(rel.id) }, modifier = Modifier.size(32.dp)) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete release",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
            SelectionContainer {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = rel.name?.ifBlank { rel.tagName } ?: rel.tagName,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (!rel.body.isNullOrBlank()) {
                  ExpandableTextBlock(
                    text = rel.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    collapsedLines = 4,
                  )
                }
              }
            }
            if (apkAssets.isNotEmpty()) {
              Spacer(modifier = Modifier.height(2.dp))
              apkAssets.forEach { asset ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Android,
                    contentDescription = null,
                    tint = SyncActiveColor,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "${asset.name} (${ApkInstallerHelper.formatBytes(asset.size)})",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Button(
                    onClick = { onInstallReleaseApk(asset) },
                    enabled = !isDownloadingApk,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(30.dp),
                  ) {
                    Text("Install", style = MaterialTheme.typography.labelSmall)
                  }
                  FilledTonalButton(
                    onClick = { onSaveReleaseApk(asset) },
                    enabled = !isDownloadingApk,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(30.dp),
                  ) {
                    Text(".apk", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
            Text(
              text = "Published ${formatIsoDateShort(rel.publishedAt)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (showCreateReleaseDialog) {
    var tagName by remember { mutableStateOf("v1.0.0") }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var isPrerelease by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showCreateReleaseDialog = false },
      title = { Text("Publish Release") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = tagName,
            onValueChange = { tagName = it.replace(" ", "-") },
            label = { Text("Tag (e.g. v1.2.0)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Release Title (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Release Notes") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Mark as Pre-release", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isPrerelease, onCheckedChange = { isPrerelease = it })
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showCreateReleaseDialog = false
            onCreateRelease(tagName, title, notes, isPrerelease)
          },
          enabled = tagName.isNotBlank(),
        ) { Text("Publish") }
      },
      dismissButton = {
        TextButton(onClick = { showCreateReleaseDialog = false }) { Text("Cancel") }
      },
    )
  }
}
