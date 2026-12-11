package com.jhdev.github.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.sync.TransferActionKind
import com.jhdev.github.sync.TransferDestination
import com.jhdev.github.sync.TransferDirection
import com.jhdev.github.sync.TransferForegroundService
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.languageDotColor
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SyncPulsePill(
  isSyncing: Boolean,
  isRealtimeEnabled: Boolean,
  lastSyncMs: Long,
  isOnline: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "sync_pulse")
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 0.9f,
    targetValue = 1.15f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1000),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "dot_scale",
  )
  val spinAngle by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1000, easing = LinearEasing),
    ),
    label = "sync_spin",
  )

  val containerColor by animateColorAsState(
    targetValue = when {
      !isOnline -> MaterialTheme.colorScheme.surfaceContainerHigh
      isSyncing -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.secondaryContainer
    },
    label = "pill_bg",
  )

  Surface(
    shape = RoundedCornerShape(50),
    color = containerColor,
    modifier = modifier.animateContentSize(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(16.dp),
      ) {
        when {
          !isOnline -> Icon(
            imageVector = Icons.Rounded.CloudOff,
            contentDescription = "Offline",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          isSyncing -> Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Syncing",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
              .size(14.dp)
              .rotate(spinAngle),
          )
          else -> Box(
            modifier = Modifier
              .size(8.dp)
              .scale(if (isRealtimeEnabled) pulseScale else 1f)
              .clip(CircleShape)
              .background(if (isRealtimeEnabled) SyncActiveColor else MaterialTheme.colorScheme.outline),
          )
        }
      }
      Spacer(modifier = Modifier.width(6.dp))
      val label = when {
        !isOnline -> if (lastSyncMs > 0L) "Offline • ${formatTimeAgo(lastSyncMs)}" else "Offline Cache"
        isSyncing -> "Syncing..."
        isRealtimeEnabled && lastSyncMs > 0L -> "Live • ${formatTimeAgo(lastSyncMs)}"
        lastSyncMs > 0L -> "Synced ${formatTimeAgo(lastSyncMs)}"
        else -> "Live Sync"
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (!isOnline) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
fun VisibilityBadge(isPrivate: Boolean, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = if (isPrivate) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
      Icon(
        imageVector = if (isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
        contentDescription = if (isPrivate) "Private" else "Public",
        tint = if (isPrivate) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(12.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = if (isPrivate) "Private" else "Public",
        style = MaterialTheme.typography.labelSmall,
        color = if (isPrivate) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

@Composable
fun LanguageDotLabel(
  language: String,
  displayText: String = language,
  modifier: Modifier = Modifier,
) {
  if (language.isBlank() && displayText.isBlank()) return
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier,
  ) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .clip(CircleShape)
        .background(languageDotColor(language)),
    )
    Spacer(modifier = Modifier.width(5.dp))
    Text(
      text = displayText,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

@Composable
fun ConfirmDeleteRepoDialog(
  fullName: String,
  quickConfirmOnly: Boolean = false,
  onDismiss: () -> Unit,
  onConfirmDelete: () -> Unit,
) {
  var typedText by remember { mutableStateOf("") }
  val matches = quickConfirmOnly || typedText.trim() == fullName

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Rounded.DeleteForever,
        contentDescription = "Delete repository",
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(32.dp),
      )
    },
    title = {
      Text(
        text = if (quickConfirmOnly) "Confirm Quick Delete?" else "Delete Repository?",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "This permanently deletes $fullName, its code, issues, and commit history on GitHub.",
          style = MaterialTheme.typography.bodyMedium,
        )
        if (!quickConfirmOnly) {
          Text(
            text = "Type $fullName below to confirm:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
          )
          OutlinedTextField(
            value = typedText,
            onValueChange = { typedText = it },
            singleLine = true,
            placeholder = { Text(fullName, fontFamily = JetBrainsMonoFamily) },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("confirm_delete_repo_input"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmDelete,
        enabled = matches,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
        modifier = Modifier.testTag("confirm_delete_repo_button"),
      ) {
        Text(if (quickConfirmOnly) "Delete Now" else "Delete Permanently")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRepoDialog(
  onDismiss: () -> Unit,
  onCreate: (name: String, description: String, isPrivate: Boolean, autoInit: Boolean, gitignore: String?, license: String?) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var isPrivate by remember { mutableStateOf(false) }
  var autoInit by remember { mutableStateOf(true) }
  val gitignoreOptions = listOf("None", "Android", "Kotlin", "Node", "Python", "Java")
  val licenseOptions = listOf("None", "mit", "apache-2.0", "gpl-3.0")
  var selectedGitignore by remember { mutableStateOf("None") }
  var selectedLicense by remember { mutableStateOf("None") }
  var expandGitignore by remember { mutableStateOf(false) }
  var expandLicense by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create Repository", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it.replace(" ", "-") },
          label = { Text("Repository Name") },
          placeholder = { Text("my-awesome-project") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("create_repo_name_input"),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Description (optional)") },
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("create_repo_desc_input"),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Private Repository", style = MaterialTheme.typography.titleSmall)
            Text("Only you & collaborators can see", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = isPrivate,
            onCheckedChange = { isPrivate = it },
            modifier = Modifier.testTag("create_repo_private_switch"),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Initialize with README", style = MaterialTheme.typography.titleSmall)
            Text("Recommended for direct editing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = autoInit,
            onCheckedChange = { autoInit = it },
          )
        }

        ExposedDropdownMenuBox(
          expanded = expandGitignore,
          onExpandedChange = { expandGitignore = !expandGitignore },
        ) {
          OutlinedTextField(
            value = selectedGitignore,
            onValueChange = {},
            readOnly = true,
            label = { Text(".gitignore template") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandGitignore) },
            modifier = Modifier
              .menuAnchor(MenuAnchorType.PrimaryNotEditable)
              .fillMaxWidth(),
          )
          ExposedDropdownMenu(
            expanded = expandGitignore,
            onDismissRequest = { expandGitignore = false },
          ) {
            gitignoreOptions.forEach { option ->
              DropdownMenuItem(
                text = { Text(option) },
                onClick = {
                  selectedGitignore = option
                  expandGitignore = false
                },
              )
            }
          }
        }

        ExposedDropdownMenuBox(
          expanded = expandLicense,
          onExpandedChange = { expandLicense = !expandLicense },
        ) {
          OutlinedTextField(
            value = selectedLicense,
            onValueChange = {},
            readOnly = true,
            label = { Text("License") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandLicense) },
            modifier = Modifier
              .menuAnchor(MenuAnchorType.PrimaryNotEditable)
              .fillMaxWidth(),
          )
          ExposedDropdownMenu(
            expanded = expandLicense,
            onDismissRequest = { expandLicense = false },
          ) {
            licenseOptions.forEach { option ->
              DropdownMenuItem(
                text = { Text(option) },
                onClick = {
                  selectedLicense = option
                  expandLicense = false
                },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onCreate(
            name.trim(),
            description.trim(),
            isPrivate,
            autoInit,
            selectedGitignore.takeIf { it != "None" },
            selectedLicense.takeIf { it != "None" },
          )
        },
        enabled = name.trim().isNotEmpty(),
        modifier = Modifier.testTag("confirm_create_repo_button"),
      ) {
        Text("Create")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun AnimatedStatCard(
  label: String,
  value: String,
  accent: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  val scale by animateFloatAsState(
    targetValue = 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "stat_scale",
  )
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier
      .scale(scale)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = accent,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

fun parseIsoEpochMs(iso: String?): Long? {
  if (iso.isNullOrBlank()) return null
  return runCatching {
    Instant.parse(iso.trim()).toEpochMilli()
  }.getOrNull() ?: runCatching {
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(iso.trim().take(19))?.time
  }.getOrNull()
}

fun formatTimeAgo(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
  if (epochMs <= 0L) return "Never"
  val diffSec = ((nowMs - epochMs) / 1000L).coerceAtLeast(0L)
  return when {
    diffSec < 10L -> "Just now"
    diffSec < 60L -> "${diffSec}s ago"
    diffSec < 3600L -> "${diffSec / 60L}m ago"
    diffSec < 86400L -> "${diffSec / 3600L}h ago"
    diffSec < 7L * 86400L -> "${diffSec / 86400L}d ago"
    diffSec < 30L * 86400L -> "${diffSec / (7L * 86400L)}w ago"
    diffSec < 365L * 86400L -> "${diffSec / (30L * 86400L)}mo ago"
    else -> "${diffSec / (365L * 86400L)}y ago"
  }
}

fun formatShortTime(timestampMs: Long): String {
  if (timestampMs <= 0L) return "Never"
  val clock = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
  return "$clock (${formatTimeAgo(timestampMs)})"
}

fun formatIsoDateShort(iso: String?): String {
  if (iso.isNullOrBlank()) return "—"
  val epoch = parseIsoEpochMs(iso)
  val dateStr = if (epoch != null) {
    SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epoch))
  } else {
    iso.take(10)
  }
  return if (epoch != null) "$dateStr • ${formatTimeAgo(epoch)}" else dateStr
}

@Composable
fun ExpandableTextBlock(
  text: String,
  style: TextStyle = MaterialTheme.typography.bodySmall,
  color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  fontWeight: FontWeight? = null,
  fontFamily: FontFamily? = null,
  collapsedLines: Int = 2,
  alwaysShowChevron: Boolean = false,
  expandLabel: String = "View",
  collapseLabel: String = "Less",
  modifier: Modifier = Modifier,
) {
  if (text.isBlank()) return
  var expanded by remember(text) { mutableStateOf(false) }
  var hasOverflow by remember(text) { mutableStateOf(false) }
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 90f else 0f,
    label = "expand_chevron_rot",
  )

  Column(
    modifier = modifier
      .animateContentSize()
      .then(
        if (hasOverflow || expanded || alwaysShowChevron) {
          Modifier.clickable { expanded = !expanded }
        } else {
          Modifier
        },
      ),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = text,
        style = style,
        color = color,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
          if (!expanded) {
            hasOverflow = result.hasVisualOverflow || text.contains('\n') && result.lineCount >= collapsedLines
          }
        },
        modifier = Modifier.weight(1f),
      )
      if (hasOverflow || expanded || alwaysShowChevron) {
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            Text(
              text = if (expanded) collapseLabel else expandLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Icon(
              imageVector = Icons.Rounded.ChevronRight,
              contentDescription = if (expanded) "Collapse details" else "Expand details",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier
                .size(15.dp)
                .rotate(chevronRotation),
            )
          }
        }
      }
    }
  }
}

@Composable
fun rememberNotificationPermissionRunner(): (onProceed: () -> Unit) -> Unit {
  val context = LocalContext.current
  var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

  val launcher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) {
    val action = pendingAction
    pendingAction = null
    action?.invoke()
  }

  return remember(context, launcher) {
    { onProceed ->
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
          onProceed()
        } else {
          pendingAction = onProceed
          launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
      } else {
        onProceed()
      }
    }
  }
}

@Composable
fun TransferProgressBanner(
  status: ActiveTransferStatus,
  onOpenTarget: (TransferDestination) -> Unit,
  onDismiss: () -> Unit,
  onStop: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val animatedProgress by animateFloatAsState(
    targetValue = (status.progressPercent.coerceIn(0, 100)) / 100f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "transfer_progress_anim",
  )

  val isSuccess = status.isSuccess == true
  val isFailure = !status.isRunning && status.isSuccess == false

  val containerColor by animateColorAsState(
    targetValue = when {
      isFailure -> MaterialTheme.colorScheme.errorContainer
      isSuccess -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.surfaceContainerLowest
    },
    label = "transfer_banner_bg",
  )

  val borderColor = when {
    isFailure -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
    isSuccess -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
  }

  val targetDest = if (status.isRunning) status.sourceDestination else status.completionDestination

  fun handleOpenDestination() {
    if (!status.isRunning) {
      NotificationManagerCompat.from(context).cancel(status.completionNotifId)
      NotificationManagerCompat.from(context).cancel(TransferForegroundService.NOTIFICATION_ID_COMPLETE)
      onDismiss()
    }
    onOpenTarget(targetDest)
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = containerColor,
    shadowElevation = if (!status.isRunning) 6.dp else 2.dp,
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .border(1.2.dp, borderColor, RoundedCornerShape(20.dp))
      .clickable { handleOpenDestination() }
      .testTag("transfer_progress_banner"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = CircleShape,
          color = when {
            isFailure -> MaterialTheme.colorScheme.error
            isSuccess -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.primaryContainer
          },
          modifier = Modifier.size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = when {
                isFailure -> Icons.Rounded.ErrorOutline
                isSuccess -> Icons.Rounded.CheckCircle
                status.direction == TransferDirection.EXPORT -> Icons.Rounded.Download
                else -> Icons.Rounded.FileUpload
              },
              contentDescription = null,
              tint = when {
                isFailure -> MaterialTheme.colorScheme.onError
                isSuccess -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onPrimaryContainer
              },
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = status.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          ExpandableTextBlock(
            text = status.stageDetail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            collapsedLines = 2,
          )
        }

        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.primary,
        ) {
          Text(
            text = "${status.progressPercent}%",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
              .padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag("transfer_percent_badge"),
          )
        }

        if (status.isRunning && status.actionKind == TransferActionKind.MONITOR_APK_BUILD && onStop != null) {
          IconButton(
            onClick = onStop,
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.StopCircle,
              contentDescription = "Stop build watcher",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(20.dp),
            )
          }
        } else if (!status.isRunning) {
          IconButton(
            onClick = {
              NotificationManagerCompat.from(context).cancel(status.completionNotifId)
              NotificationManagerCompat.from(context).cancel(TransferForegroundService.NOTIFICATION_ID_COMPLETE)
              onDismiss()
            },
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Dismiss notification banner",
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      LinearProgressIndicator(
        progress = { animatedProgress },
        modifier = Modifier
          .fillMaxWidth()
          .height(7.dp)
          .clip(RoundedCornerShape(50)),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        val ageLabel = formatTimeAgo(status.startedAtMs)
        Text(
          text = when {
            status.isRunning -> "Active ($ageLabel) • Tap to open"
            isSuccess -> "Finished $ageLabel • Tap to open & clear"
            else -> "Stopped $ageLabel • Tap to return"
          },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalButton(
          onClick = { handleOpenDestination() },
          shape = RoundedCornerShape(50),
          modifier = Modifier.height(34.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = if (targetDest.owner != null && targetDest.repo != null) "Open Repo" else "View",
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }
  }
}

@Composable
fun FloatingTransferCircleBubble(
  status: ActiveTransferStatus,
  allTransfers: List<ActiveTransferStatus> = listOf(status),
  onOpenTarget: (TransferDestination) -> Unit,
  onHide: () -> Unit,
  onDismiss: () -> Unit,
  onDismissTask: (String) -> Unit = { onDismiss() },
  onStopTask: (ActiveTransferStatus) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val tasks = if (allTransfers.isEmpty()) listOf(status) else allTransfers
  val runningTasks = tasks.filter { it.isRunning }
  val isAnyRunning = runningTasks.isNotEmpty()
  val aggregatePercent = if (isAnyRunning) {
    runningTasks.map { it.progressPercent.coerceIn(0, 100) }.average().roundToInt()
  } else {
    tasks.last().progressPercent.coerceIn(0, 100)
  }

  val animatedProgress by animateFloatAsState(
    targetValue = aggregatePercent / 100f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "circle_transfer_progress",
  )

  val haloTransition = rememberInfiniteTransition(label = "bubble_halo")
  val haloScale by haloTransition.animateFloat(
    initialValue = 1f,
    targetValue = 1.15f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "bubble_halo_scale",
  )

  val anyFailure = !isAnyRunning && tasks.any { it.isSuccess == false }
  val allSuccess = !isAnyRunning && tasks.all { it.isSuccess == true }
  var expandedMenu by remember { mutableStateOf(false) }
  var isDragging by remember { mutableStateOf(false) }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val bubbleSizePx = with(density) { 56.dp.toPx() }
    val marginPx = with(density) { 14.dp.toPx() }
    val bottomSafePx = with(density) { 92.dp.toPx() }
    val maxX = (constraints.maxWidth.toFloat() - bubbleSizePx - marginPx).coerceAtLeast(marginPx)
    val maxY = (constraints.maxHeight.toFloat() - bubbleSizePx - bottomSafePx).coerceAtLeast(marginPx)

    var initialized by remember { mutableStateOf(false) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(maxX, maxY) {
      if (!initialized) {
        offsetX = maxX
        offsetY = maxY
        initialized = true
      } else {
        offsetX = offsetX.coerceIn(marginPx, maxX)
        offsetY = offsetY.coerceIn(marginPx, maxY)
      }
    }

    val nearBottomHideZone = isDragging && offsetY >= (maxY - with(density) { 26.dp.toPx() })

    if (expandedMenu) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.24f))
          .clickable { expandedMenu = false },
      )
    }

    if (isDragging) {
      Surface(
        shape = RoundedCornerShape(50),
        color = if (nearBottomHideZone) {
          MaterialTheme.colorScheme.errorContainer
        } else {
          MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f)
        },
        shadowElevation = 6.dp,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 26.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.VisibilityOff,
            contentDescription = null,
            tint = if (nearBottomHideZone) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (nearBottomHideZone) "Release to hide bubble" else "Drag down to hide",
            style = MaterialTheme.typography.labelMedium,
            color = if (nearBottomHideZone) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.inverseOnSurface,
          )
        }
      }
    }

    val bubbleBg = when {
      anyFailure -> MaterialTheme.colorScheme.errorContainer
      allSuccess -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val ringColor = when {
      anyFailure -> MaterialTheme.colorScheme.error
      allSuccess -> SyncActiveColor
      else -> MaterialTheme.colorScheme.primary
    }

    if (expandedMenu) {
      val panelWidthDp = 284.dp
      val panelWidthPx = with(density) { panelWidthDp.toPx() }
      val gapPx = with(density) { 12.dp.toPx() }
      var measuredPanelHeightPx by remember(tasks.size) { mutableIntStateOf(0) }
      val estimatedPanelHeightPx = with(density) { ((tasks.size.coerceAtMost(3) * 92) + 72).dp.toPx() }
      val effectivePanelHeightPx = if (measuredPanelHeightPx > 0) measuredPanelHeightPx.toFloat() else estimatedPanelHeightPx
      val spaceAbove = (offsetY - marginPx).coerceAtLeast(0f)
      val spaceBelow = (constraints.maxHeight.toFloat() - bottomSafePx - (offsetY + bubbleSizePx)).coerceAtLeast(0f)
      val openAbove = spaceAbove >= effectivePanelHeightPx + gapPx || spaceAbove >= spaceBelow
      val availableMaxHeightDp = with(density) {
        val maxSpanPx = if (openAbove) {
          (spaceAbove - gapPx).coerceAtLeast(160f)
        } else {
          (spaceBelow - gapPx).coerceAtLeast(160f)
        }
        (maxSpanPx - with(density) { 70.dp.toPx() }).coerceAtLeast(120f).toDp().coerceAtMost(240.dp)
      }
      val panelX = (offsetX + bubbleSizePx - panelWidthPx).coerceIn(
        marginPx,
        (constraints.maxWidth.toFloat() - panelWidthPx - marginPx).coerceAtLeast(marginPx),
      )
      val panelY = if (openAbove) {
        (offsetY - effectivePanelHeightPx - gapPx).coerceAtLeast(marginPx)
      } else {
        (offsetY + bubbleSizePx + gapPx).coerceAtMost(
          (constraints.maxHeight.toFloat() - effectivePanelHeightPx - bottomSafePx).coerceAtLeast(marginPx),
        )
      }

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
        modifier = Modifier
          .offset { IntOffset(panelX.roundToInt(), panelY.roundToInt()) }
          .width(panelWidthDp)
          .onSizeChanged { measuredPanelHeightPx = it.height }
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = if (runningTasks.isNotEmpty()) {
                "${runningTasks.size} Running • ${tasks.size} Task(s)"
              } else {
                "${tasks.size} Completed Task(s)"
              },
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = {
                expandedMenu = false
                onHide()
              },
              contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
              modifier = Modifier.height(30.dp),
            ) {
              Text("Hide", style = MaterialTheme.typography.labelSmall)
            }
          }

          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = availableMaxHeightDp)
              .verticalScroll(rememberScrollState()),
          ) {
            tasks.forEachIndexed { idx, task ->
              if (idx > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
              }
              val taskDest = if (task.isRunning) task.sourceDestination else task.completionDestination
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = task.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "${task.progressPercent}% • ${formatTimeAgo(task.startedAtMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = if (task.isSuccess == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                  )
                }
                Text(
                  text = task.stageDetail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  FilledTonalButton(
                    onClick = {
                      expandedMenu = false
                      if (!task.isRunning) {
                        NotificationManagerCompat.from(context).cancel(task.completionNotifId)
                        NotificationManagerCompat.from(context).cancel(TransferForegroundService.NOTIFICATION_ID_COMPLETE)
                        onDismissTask(task.id)
                      }
                      onOpenTarget(taskDest)
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp),
                  ) {
                    Text("Open", style = MaterialTheme.typography.labelSmall)
                  }
                  if (task.isRunning && task.actionKind == TransferActionKind.MONITOR_APK_BUILD) {
                    OutlinedButton(
                      onClick = { onStopTask(task) },
                      shape = RoundedCornerShape(50),
                      contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                      modifier = Modifier.height(28.dp),
                    ) {
                      Text("Stop", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                  } else if (!task.isRunning) {
                    OutlinedButton(
                      onClick = {
                        NotificationManagerCompat.from(context).cancel(task.completionNotifId)
                        NotificationManagerCompat.from(context).cancel(TransferForegroundService.NOTIFICATION_ID_COMPLETE)
                        onDismissTask(task.id)
                      },
                      shape = RoundedCornerShape(50),
                      contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                      modifier = Modifier.height(28.dp),
                    ) {
                      Text("Dismiss", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) },
    ) {
      if (isAnyRunning) {
        Box(
          modifier = Modifier
            .size(64.dp)
            .scale(haloScale)
            .clip(CircleShape)
            .background(ringColor.copy(alpha = 0.16f)),
        )
      }
      Surface(
        shape = CircleShape,
        color = bubbleBg,
        shadowElevation = 8.dp,
        modifier = Modifier
          .size(56.dp)
          .border(1.6.dp, ringColor.copy(alpha = 0.55f), CircleShape)
          .pointerInput(maxX, maxY) {
            detectDragGestures(
              onDragStart = {
                isDragging = true
                expandedMenu = false
              },
              onDragEnd = {
                val shouldHide = offsetY >= (maxY - with(density) { 26.dp.toPx() })
                isDragging = false
                if (shouldHide) {
                  onHide()
                }
              },
              onDragCancel = { isDragging = false },
              onDrag = { change, dragAmount ->
                change.consume()
                offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxX)
                offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxY)
              },
            )
          }
          .clickable { expandedMenu = !expandedMenu }
          .testTag("floating_transfer_bubble"),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          CircularProgressIndicator(
            progress = { if (isAnyRunning) animatedProgress else 1f },
            strokeWidth = 4.dp,
            color = ringColor,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(48.dp),
          )
          when {
            allSuccess -> Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = "Transfers complete",
              tint = SyncActiveColor,
              modifier = Modifier.size(22.dp),
            )
            anyFailure -> Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = "Transfer failed",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(22.dp),
            )
            else -> Text(
              text = "$aggregatePercent%",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }
      }
      if (tasks.size > 1) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.tertiary,
          shadowElevation = 4.dp,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .offset(x = 2.dp, y = (-2).dp),
        ) {
          Text(
            text = "${tasks.size}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiary,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
          )
        }
      }
    }
  }
}
