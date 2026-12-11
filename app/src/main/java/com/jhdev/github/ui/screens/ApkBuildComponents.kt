package com.jhdev.github.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.WorkflowDto
import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.ui.components.formatIsoDateShort
import com.jhdev.github.ui.components.formatTimeAgo
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.WarningAmberColor
import com.jhdev.github.util.ApkBuildFilterHelper
import com.jhdev.github.util.ApkDetailedInfo
import com.jhdev.github.util.ApkInstallerHelper
import java.io.File

@Composable
fun ApkBuildStudioSection(
  selectedBranch: String,
  workflows: List<WorkflowDto>,
  repoArtifacts: List<ArtifactDto>,
  localApkFiles: List<File>,
  pendingInstallApkFile: File?,
  localApkDetailsMap: Map<String, ApkDetailedInfo> = emptyMap(),
  activeRepoBuilds: List<ActiveTransferStatus> = emptyList(),
  apkWorkflowHasPushTrigger: Boolean = false,
  canEdit: Boolean,
  isBusyAction: Boolean,
  isPollingApkBuild: Boolean,
  isDownloadingApk: Boolean,
  apkDownloadProgress: Int,
  apkDownloadLabel: String,
  onSetupAndBuildApk: (triggerImmediately: Boolean) -> Unit,
  onTriggerApkBuild: (workflowId: Long?) -> Unit,
  onStopPolling: (transferId: String?) -> Unit,
  onRefreshActions: () -> Unit,
  onInstallArtifactApk: (ArtifactDto) -> Unit,
  onSaveArtifactApk: (ArtifactDto) -> Unit,
  onInstallLocalApk: (File) -> Unit,
  onSaveLocalApk: (File) -> Unit,
) {
  val apkWorkflows = remember(workflows) {
    ApkBuildFilterHelper.filterApkWorkflows(workflows)
  }
  val filteredArtifacts = remember(repoArtifacts) {
    repoArtifacts.filter { ApkBuildFilterHelper.isApkArtifact(it) }
  }

  val preferredWorkflow = remember(apkWorkflows) {
    apkWorkflows.firstOrNull { it.path.contains("build-apk", ignoreCase = true) }
      ?: apkWorkflows.firstOrNull {
        it.name.contains("apk", ignoreCase = true) ||
          it.name.contains("android", ignoreCase = true) ||
          it.name.contains("build", ignoreCase = true)
      }
      ?: apkWorkflows.firstOrNull()
  }
  var chosenWorkflowId by remember(preferredWorkflow) { mutableStateOf(preferredWorkflow?.id) }
  var showWorkflowPicker by remember { mutableStateOf(false) }

  var builderExpanded by remember { mutableStateOf(true) }
  var artifactsExpanded by remember { mutableStateOf(true) }
  var localApksExpanded by remember { mutableStateOf(true) }

  val activeWorkflow = apkWorkflows.firstOrNull { it.id == chosenWorkflowId } ?: preferredWorkflow
  val hasBuildApkWorkflow = apkWorkflows.any {
    it.path.contains("build-apk", ignoreCase = true) || it.name.contains("apk", ignoreCase = true)
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        .animateContentSize()
        .testTag("apk_build_studio_card"),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { builderExpanded = !builderExpanded },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(34.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Android,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Direct APK Builder",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Branch: $selectedBranch • Build on click only",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onRefreshActions,
              enabled = !isBusyAction,
              modifier = Modifier
                .size(34.dp)
                .testTag("refresh_apk_studio_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh builds & APKs",
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { builderExpanded = !builderExpanded },
              modifier = Modifier.size(34.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = if (builderExpanded) "Collapse APK builder" else "Expand APK builder",
                modifier = Modifier
                  .size(18.dp)
                  .rotate(if (builderExpanded) 90f else 0f),
              )
            }
          }
        }

        if (builderExpanded) {
          if (apkWorkflowHasPushTrigger && canEdit) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = WarningAmberColor.copy(alpha = 0.14f),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, WarningAmberColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.WarningAmber,
                  contentDescription = null,
                  tint = WarningAmberColor,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (hasBuildApkWorkflow) {
                    "Auto-build on push is enabled in build-apk.yml. Tap Update YML to switch to click-only builds."
                  } else {
                    "Auto-build on push is enabled in ${activeWorkflow?.path?.substringAfterLast('/') ?: "workflow"}. Tap Add YML for click-only build-apk.yml."
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          if (apkWorkflows.isNotEmpty()) {
            Box {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                onClick = { if (apkWorkflows.size > 1) showWorkflowPicker = true },
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = activeWorkflow?.name ?: "Build Workflow",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = activeWorkflow?.path.orEmpty(),
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMonoFamily,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (apkWorkflows.size > 1) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Select workflow")
                  }
                }
              }
              DropdownMenu(
                expanded = showWorkflowPicker,
                onDismissRequest = { showWorkflowPicker = false },
              ) {
                apkWorkflows.forEach { wf ->
                  DropdownMenuItem(
                    text = { Text("${wf.name} (${wf.path.substringAfterLast('/')})") },
                    onClick = {
                      chosenWorkflowId = wf.id
                      showWorkflowPicker = false
                    },
                  )
                }
              }
            }
          } else {
            Text(
              text = "No APK build workflow yet. Tap Setup & Build APK to add manual click-only .github/workflows/build-apk.yml.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (activeRepoBuilds.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              activeRepoBuilds.forEach { buildTask ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.secondaryContainer,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                  ) {
                    CircularProgressIndicator(
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "${buildTask.title} (${buildTask.progressPercent}% • ${formatTimeAgo(buildTask.startedAtMs)})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = buildTask.stageDetail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    TextButton(
                      onClick = { onStopPolling(buildTask.id) },
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                      modifier = Modifier.height(32.dp),
                    ) {
                      Icon(Icons.Rounded.Stop, contentDescription = "Stop build watcher", modifier = Modifier.size(15.dp))
                      Spacer(modifier = Modifier.width(3.dp))
                      Text("Stop", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }
            }
          } else if (isPollingApkBuild) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Building APK on GitHub Actions... auto-downloading when ready",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = { onStopPolling(null) },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                  modifier = Modifier.height(30.dp),
                ) {
                  Icon(Icons.Rounded.Stop, contentDescription = "Stop auto-refresh", modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text("Stop", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }

          if (isDownloadingApk) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = apkDownloadLabel.ifBlank { "Downloading APK..." },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "$apkDownloadProgress%",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                )
              }
              LinearProgressIndicator(
                progress = { (apkDownloadProgress.coerceIn(0, 100)) / 100f },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }

          if (canEdit) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (activeWorkflow != null) {
                Button(
                  onClick = { onTriggerApkBuild(activeWorkflow.id) },
                  enabled = !isBusyAction,
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("build_apk_now_button"),
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = if (activeRepoBuilds.isNotEmpty()) "Queue Build" else "Build & Install",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
              if (activeWorkflow == null) {
                Button(
                  onClick = { onSetupAndBuildApk(true) },
                  enabled = !isBusyAction && !isDownloadingApk,
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("setup_build_apk_button"),
                ) {
                  Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Build & Install",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              } else {
                OutlinedButton(
                  onClick = { onSetupAndBuildApk(false) },
                  enabled = !isBusyAction && !isDownloadingApk,
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag(
                      if (hasBuildApkWorkflow) "update_build_apk_button" else "setup_build_apk_button",
                    ),
                ) {
                  Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = if (hasBuildApkWorkflow) "Update YML" else "Add YML",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }
    }

    if (pendingInstallApkFile != null && pendingInstallApkFile.exists()) {
      val pendingInfo = localApkDetailsMap[pendingInstallApkFile.absolutePath]
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(10.dp),
        ) {
          if (pendingInfo?.iconBitmap != null) {
            Image(
              bitmap = pendingInfo.iconBitmap.asImageBitmap(),
              contentDescription = pendingInfo.appLabel,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp)),
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.InstallMobile,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(22.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = pendingInfo?.appLabel?.ifBlank { "Ready to Install" } ?: "Ready to Install",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = pendingInfo?.let {
                "${it.packageName} • v${it.versionName} (${it.versionCode})"
              } ?: pendingInstallApkFile.name,
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Button(
            onClick = { onInstallLocalApk(pendingInstallApkFile) },
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.height(34.dp),
          ) {
            Text("Install", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    if (filteredArtifacts.isNotEmpty()) {
      CollapsibleSectionHeader(
        title = "Built APK Artifacts (${filteredArtifacts.size})",
        expanded = artifactsExpanded,
        onToggle = { artifactsExpanded = !artifactsExpanded },
      )
      if (artifactsExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          filteredArtifacts.take(6).forEach { artifact ->
            ArtifactDownloadRow(
              artifact = artifact,
              isBusy = isDownloadingApk,
              onInstallClick = { onInstallArtifactApk(artifact) },
              onSaveClick = { onSaveArtifactApk(artifact) },
            )
          }
        }
      }
    }

    if (localApkFiles.isNotEmpty()) {
      CollapsibleSectionHeader(
        title = "Downloaded APKs (${localApkFiles.size})",
        expanded = localApksExpanded,
        onToggle = { localApksExpanded = !localApksExpanded },
      )
      if (localApksExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          localApkFiles.take(5).forEach { apkFile ->
            val info = localApkDetailsMap[apkFile.absolutePath]
            var expandedDetails by remember(apkFile.absolutePath) { mutableStateOf(false) }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                .animateContentSize(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expandedDetails = !expandedDetails },
                ) {
                  if (info?.iconBitmap != null) {
                    Image(
                      bitmap = info.iconBitmap.asImageBitmap(),
                      contentDescription = info.appLabel,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp)),
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Rounded.CheckCircle,
                      contentDescription = null,
                      tint = SyncActiveColor,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = info?.appLabel?.ifBlank { null }
                        ?: apkFile.name.substringAfter("_art").substringAfter("_rel").substringAfter("_").ifBlank { apkFile.name },
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = info?.let {
                        "${it.packageName} • v${it.versionName} (${it.versionCode})"
                      } ?: "${ApkInstallerHelper.formatBytes(apkFile.length())} • Cached & ready",
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMonoFamily,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = if (expandedDetails) "Collapse APK details" else "Expand APK details",
                    modifier = Modifier
                      .size(18.dp)
                      .rotate(if (expandedDetails) 90f else 0f),
                  )
                }

                if (expandedDetails) {
                  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = "Size: ${ApkInstallerHelper.formatBytes(apkFile.length())} • ${formatTimeAgo(apkFile.lastModified())}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (info != null) {
                      Text(
                        text = "SDK: min ${info.minSdk} / target ${info.targetSdk}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      if (info.sha1Fingerprint.isNotBlank()) {
                        Text(
                          text = "SHA-1: ${info.sha1Fingerprint}",
                          style = MaterialTheme.typography.labelSmall,
                          fontFamily = JetBrainsMonoFamily,
                          color = MaterialTheme.colorScheme.primary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                    Text(
                      text = "File: ${apkFile.name}",
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMonoFamily,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Button(
                    onClick = { onInstallLocalApk(apkFile) },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                      .weight(1f)
                      .height(34.dp),
                  ) {
                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Install", style = MaterialTheme.typography.labelSmall)
                  }
                  OutlinedButton(
                    onClick = { onSaveLocalApk(apkFile) },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp),
                  ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save .apk", style = MaterialTheme.typography.labelSmall)
                  }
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
internal fun CollapsibleSectionHeader(
  title: String,
  expanded: Boolean,
  onToggle: () -> Unit,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .clickable { onToggle() }
      .padding(vertical = 4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.weight(1f),
    ) {
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .size(18.dp)
          .rotate(if (expanded) 90f else 0f),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (trailingContent != null) {
      trailingContent()
    }
  }
}

@Composable
fun ArtifactDownloadRow(
  artifact: ArtifactDto,
  isBusy: Boolean,
  onInstallClick: () -> Unit,
  onSaveClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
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
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Android,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = artifact.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${ApkInstallerHelper.formatBytes(artifact.sizeInBytes)} • ${formatIsoDateShort(artifact.createdAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = onInstallClick,
          enabled = !isBusy && !artifact.expired,
          shape = RoundedCornerShape(50),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .height(34.dp)
            .testTag("install_artifact_${artifact.id}"),
        ) {
          Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Install", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
        FilledTonalButton(
          onClick = onSaveClick,
          enabled = !isBusy && !artifact.expired,
          shape = RoundedCornerShape(50),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .height(34.dp)
            .testTag("save_artifact_${artifact.id}"),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Save .apk", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}
