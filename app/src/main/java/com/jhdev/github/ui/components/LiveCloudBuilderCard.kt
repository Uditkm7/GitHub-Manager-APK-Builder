package com.jhdev.github.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.WarningAmberColor
import com.jhdev.github.util.ApkDetailedInfo
import com.jhdev.github.util.CloudBuildStepStatus
import com.jhdev.github.util.CloudBuildTelemetry
import java.io.File

@Composable
fun LiveCloudBuilderCard(
  telemetry: CloudBuildTelemetry,
  appDisplayName: String,
  pendingApkFile: File?,
  apkDetailedInfo: ApkDetailedInfo?,
  isLoadingTelemetry: Boolean,
  onInstallApk: (File) -> Unit,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showShaInspector by remember { mutableStateOf(false) }
  var cardExpanded by remember(telemetry.runId) { mutableStateOf(true) }
  val isRunningNow = telemetry.status == "in_progress" || telemetry.status == "queued"
  var stepsExpanded by remember(telemetry.runId, telemetry.status) { mutableStateOf(isRunningNow) }
  var logsExpanded by remember(telemetry.runId) { mutableStateOf(false) }
  val cardChevronAngle by animateFloatAsState(
    targetValue = if (cardExpanded) 90f else 0f,
    label = "builder_card_rot",
  )
  val stepsChevronAngle by animateFloatAsState(
    targetValue = if (stepsExpanded) 90f else 0f,
    label = "steps_chevron_rot",
  )
  val logsChevronAngle by animateFloatAsState(
    targetValue = if (logsExpanded) 90f else 0f,
    label = "logs_chevron_rot",
  )

  val exportLogLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/plain"),
  ) { destUri ->
    if (destUri != null) {
      val content = telemetry.rawFullLog.ifBlank { telemetry.logs.joinToString("\n") }
      runCatching {
        context.contentResolver.openOutputStream(destUri)?.use { out ->
          out.write(content.toByteArray(Charsets.UTF_8))
        }
        Toast.makeText(context, "Saved build log", Toast.LENGTH_SHORT).show()
      }.onFailure { err ->
        Toast.makeText(context, err.message ?: "Failed saving log", Toast.LENGTH_SHORT).show()
      }
    }
  }

  val isSuccess = telemetry.status == "completed" && telemetry.conclusion == "success"
  val isCancelled = telemetry.status == "completed" && telemetry.conclusion == "cancelled"
  val isFailed = telemetry.status == "completed" && !isSuccess && !isCancelled
  val animatedProgress by animateFloatAsState(
    targetValue = (telemetry.progressPercent.coerceIn(0, 100)) / 100f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "cloud_builder_progress",
  )

  val pillBg by animateColorAsState(
    targetValue = when {
      isSuccess -> SyncActiveColor.copy(alpha = 0.16f)
      isCancelled -> WarningAmberColor.copy(alpha = 0.16f)
      isFailed -> MaterialTheme.colorScheme.errorContainer
      else -> MaterialTheme.colorScheme.primaryContainer
    },
    label = "status_pill_bg",
  )
  val pillFg = when {
    isSuccess -> Color(0xFF15803D)
    isCancelled -> WarningAmberColor
    isFailed -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.primary
  }
  val barColor = when {
    isSuccess -> Color(0xFF16A34A)
    isCancelled -> WarningAmberColor
    isFailed -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.primary
  }

  val resolvedSha1 = telemetry.sha1.ifBlank { apkDetailedInfo?.sha1Fingerprint.orEmpty() }
  val resolvedSha256 = telemetry.sha256.ifBlank { apkDetailedInfo?.sha256Fingerprint.orEmpty() }
  val completedStepsCount = telemetry.steps.count { it.status == CloudBuildStepStatus.SUCCEEDED }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    tonalElevation = 1.dp,
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
      .animateContentSize()
      .testTag("live_cloud_builder_card"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .clickable { cardExpanded = !cardExpanded },
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = appDisplayName.ifBlank { telemetry.workflowTitle },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${telemetry.workflowTitle} #${telemetry.runNumber} • ${telemetry.branch.ifBlank { "default" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = pillBg,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(
                imageVector = when {
                  isSuccess -> Icons.Rounded.CheckCircle
                  isCancelled -> Icons.Rounded.Cancel
                  isFailed -> Icons.Rounded.ErrorOutline
                  else -> Icons.Rounded.Schedule
                },
                contentDescription = telemetry.statusBadge,
                tint = pillFg,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = if (!cardExpanded && isRunningNow) {
                  "${telemetry.statusBadge} ${telemetry.progressPercent}%"
                } else {
                  telemetry.statusBadge
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = pillFg,
              )
            }
          }
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.size(32.dp),
          ) {
            if (isLoadingTelemetry) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh live build logs",
                modifier = Modifier.size(17.dp),
              )
            }
          }
          IconButton(
            onClick = { cardExpanded = !cardExpanded },
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ChevronRight,
              contentDescription = if (cardExpanded) "Collapse build monitor" else "Expand build monitor",
              modifier = Modifier
                .size(18.dp)
                .rotate(cardChevronAngle),
            )
          }
        }
      }

      if (cardExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            when {
              isSuccess -> Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = barColor,
                modifier = Modifier.size(18.dp),
              )
              isCancelled -> Icon(
                imageVector = Icons.Rounded.Cancel,
                contentDescription = null,
                tint = barColor,
                modifier = Modifier.size(18.dp),
              )
              isFailed -> Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = barColor,
                modifier = Modifier.size(18.dp),
              )
              else -> CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = barColor,
                modifier = Modifier.size(16.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = telemetry.headlineText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (telemetry.durationText.isNotBlank()) {
                Text(
                  text = telemetry.durationText,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Text(
              text = "${telemetry.progressPercent}%",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              fontFamily = JetBrainsMonoFamily,
              color = barColor,
            )
          }
          LinearProgressIndicator(
            progress = { animatedProgress },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(50)),
          )
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { showShaInspector = true },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "APK SHA-1 (Default Signature)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = resolvedSha1.ifBlank { "Awaiting keytool / APK inspection..." },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = {
                if (resolvedSha1.isNotBlank()) {
                  copyTextToClipboard(context, "APK SHA-1", resolvedSha1)
                } else {
                  showShaInspector = true
                }
              },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy APK SHA-1",
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        Button(
          onClick = { showShaInspector = true },
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF1D5CE0),
            contentColor = Color.White,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .testTag("cloud_builder_primary_cta"),
        ) {
          Icon(
            imageVector = if (pendingApkFile != null && pendingApkFile.exists()) {
              Icons.Rounded.VerifiedUser
            } else {
              Icons.Rounded.Android
            },
            contentDescription = null,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (pendingApkFile != null && pendingApkFile.exists()) {
              "INSTALL & VIEW SHA-1"
            } else {
              "INSPECT SHA-1 & DETAILS"
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (telemetry.steps.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { stepsExpanded = !stepsExpanded },
              ) {
                Icon(
                  imageVector = Icons.Rounded.ListAlt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Build Steps ($completedStepsCount/${telemetry.steps.size})",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Icon(
                  imageVector = Icons.Rounded.ChevronRight,
                  contentDescription = if (stepsExpanded) "Collapse build steps" else "Expand build steps",
                  modifier = Modifier
                    .size(18.dp)
                    .rotate(stepsChevronAngle),
                )
              }

              AnimatedVisibility(visible = stepsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  telemetry.steps.forEach { step ->
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      when (step.status) {
                        CloudBuildStepStatus.SUCCEEDED -> Icon(
                          imageVector = Icons.Rounded.CheckCircle,
                          contentDescription = "Completed",
                          tint = Color(0xFF16A34A),
                          modifier = Modifier.size(16.dp),
                        )
                        CloudBuildStepStatus.IN_PROGRESS -> CircularProgressIndicator(
                          strokeWidth = 2.dp,
                          color = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(14.dp),
                        )
                        CloudBuildStepStatus.FAILED -> Icon(
                          imageVector = Icons.Rounded.ErrorOutline,
                          contentDescription = "Failed",
                          tint = MaterialTheme.colorScheme.error,
                          modifier = Modifier.size(16.dp),
                        )
                        CloudBuildStepStatus.PENDING -> Icon(
                          imageVector = Icons.Rounded.HourglassTop,
                          contentDescription = "Pending",
                          tint = MaterialTheme.colorScheme.outline,
                          modifier = Modifier.size(14.dp),
                        )
                      }
                      Text(
                        text = step.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (step.status == CloudBuildStepStatus.FAILED) {
                          MaterialTheme.colorScheme.error
                        } else {
                          MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      if (step.detail.isNotBlank()) {
                        Text(
                          text = step.detail.removePrefix("Finished in ").removePrefix("Elapsed "),
                          style = MaterialTheme.typography.labelSmall,
                          fontFamily = JetBrainsMonoFamily,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { logsExpanded = !logsExpanded },
            ) {
              Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                tint = Color(0xFF1D5CE0),
                modifier = Modifier.size(17.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Live Logs (${telemetry.logs.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              IconButton(
                onClick = { exportLogLauncher.launch("build-run-${telemetry.runNumber}-logs.txt") },
                modifier = Modifier.size(30.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Download,
                  contentDescription = "Download logs",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
              }
              IconButton(
                onClick = {
                  val logText = telemetry.rawFullLog.ifBlank { telemetry.logs.joinToString("\n") }
                  copyTextToClipboard(context, "Live Build Logs", logText)
                },
                modifier = Modifier.size(30.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = "Copy logs",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(15.dp),
                )
              }
              IconButton(
                onClick = { logsExpanded = !logsExpanded },
                modifier = Modifier.size(30.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ChevronRight,
                  contentDescription = if (logsExpanded) "Collapse logs" else "Expand logs",
                  modifier = Modifier
                    .size(18.dp)
                    .rotate(logsChevronAngle),
                )
              }
            }

            AnimatedVisibility(visible = logsExpanded) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0D1117),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp),
                ) {
                  telemetry.logs.forEach { line ->
                    val lineColor = when {
                      line.contains("SHA-1", ignoreCase = true) ||
                        line.contains("BUILD SUCCESSFUL", ignoreCase = true) ||
                        line.contains("✓") -> Color(0xFF4ADE80)
                      line.contains("error", ignoreCase = true) ||
                        line.contains("FAILURE", ignoreCase = true) ||
                        line.contains("✗") -> Color(0xFFF87171)
                      else -> Color(0xFFE5E7EB)
                    }
                    Text(
                      text = line,
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 11.sp,
                      lineHeight = 15.sp,
                      color = lineColor,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showShaInspector) {
    AlertDialog(
      onDismissRequest = { showShaInspector = false },
      title = {
        Text("APK Signature & Build Inspector", fontWeight = FontWeight.Bold)
      },
      text = {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
          if (apkDetailedInfo != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (apkDetailedInfo.iconBitmap != null) {
                Image(
                  bitmap = apkDetailedInfo.iconBitmap.asImageBitmap(),
                  contentDescription = apkDetailedInfo.appLabel,
                  modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp)),
                )
              }
              Column {
                Text(apkDetailedInfo.appLabel, fontWeight = FontWeight.Bold)
                Text(
                  text = apkDetailedInfo.packageName,
                  style = MaterialTheme.typography.bodySmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "v${apkDetailedInfo.versionName} (${apkDetailedInfo.versionCode}) • SDK ${apkDetailedInfo.minSdk}-${apkDetailedInfo.targetSdk}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(10.dp),
            ) {
              Text("SHA-1 (Default Signature)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              Text(
                text = resolvedSha1.ifBlank { "Not printed in workflow logs yet — download APK to read certificate locally." },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily,
              )
              if (resolvedSha1.isNotBlank()) {
                TextButton(
                  onClick = { copyTextToClipboard(context, "APK SHA-1", resolvedSha1) },
                ) {
                  Text("Copy SHA-1")
                }
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(10.dp),
            ) {
              Text("SHA-256 (Default Signature)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              Text(
                text = resolvedSha256.ifBlank { "Not printed in workflow logs yet — download APK to read certificate locally." },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily,
              )
              if (resolvedSha256.isNotBlank()) {
                TextButton(
                  onClick = { copyTextToClipboard(context, "APK SHA-256", resolvedSha256) },
                ) {
                  Text("Copy SHA-256")
                }
              }
            }
          }
        }
      },
      confirmButton = {
        if (pendingApkFile != null && pendingApkFile.exists()) {
          Button(
            onClick = {
              showShaInspector = false
              onInstallApk(pendingApkFile)
            },
          ) {
            Text("Install APK")
          }
        } else {
          Button(onClick = { showShaInspector = false }) {
            Text("Done")
          }
        }
      },
      dismissButton = {
        if (pendingApkFile != null && pendingApkFile.exists()) {
          OutlinedButton(onClick = { showShaInspector = false }) {
            Text("Close")
          }
        }
      },
    )
  }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
  Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
