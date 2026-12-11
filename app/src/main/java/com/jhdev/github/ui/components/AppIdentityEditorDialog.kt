package com.jhdev.github.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.util.AndroidApkMetadataReader
import com.jhdev.github.util.AndroidProjectConfigPatcher
import com.jhdev.github.util.AndroidRepoProjectInfo
import com.jhdev.github.util.ApkDetailedInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RepoAppIdentityCard(
  projectInfo: AndroidRepoProjectInfo?,
  latestApkInfo: ApkDetailedInfo?,
  isLoading: Boolean,
  canEditRepo: Boolean,
  onRefresh: () -> Unit,
  onOpenEditor: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var cardExpanded by remember { mutableStateOf(true) }
  var expandedPaths by remember { mutableStateOf(false) }

  val decodedIconBitmap = remember(projectInfo?.iconPreviewBytes, latestApkInfo?.iconBitmap) {
    latestApkInfo?.iconBitmap
      ?: AndroidApkMetadataReader.decodeBitmapBytes(projectInfo?.iconPreviewBytes, 192)
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    tonalElevation = 1.dp,
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
      .animateContentSize()
      .testTag("repo_app_identity_card"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable { cardExpanded = !cardExpanded },
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = parseSafeColor(projectInfo?.iconBackgroundHex ?: "#1D4ED8"),
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (decodedIconBitmap != null) {
              Image(
                bitmap = decodedIconBitmap.asImageBitmap(),
                contentDescription = projectInfo?.appName ?: "App icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(12.dp)),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Android,
                contentDescription = "Android App",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = projectInfo?.appName?.ifBlank { null }
              ?: latestApkInfo?.appLabel?.ifBlank { null }
              ?: "Android Application",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val pkg = projectInfo?.applicationId?.ifBlank { null }
            ?: latestApkInfo?.packageName?.ifBlank { null }
            ?: if (isLoading) "Inspecting Gradle & Manifest..." else "Package not detected"
          Text(
            text = pkg,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontFamily = JetBrainsMonoFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val verSdk = buildList {
            val ver = projectInfo?.versionName?.ifBlank { null } ?: latestApkInfo?.versionName
            val code = projectInfo?.versionCode?.ifBlank { null } ?: latestApkInfo?.versionCode?.takeIf { it > 0 }?.toString()
            if (!ver.isNullOrBlank()) add("v$ver${if (!code.isNullOrBlank()) " ($code)" else ""}")
            val minSdk = projectInfo?.minSdk?.ifBlank { null } ?: latestApkInfo?.minSdk?.takeIf { it > 0 }?.toString()
            val targetSdk = projectInfo?.targetSdk?.ifBlank { null } ?: latestApkInfo?.targetSdk?.takeIf { it > 0 }?.toString()
            if (!minSdk.isNullOrBlank() || !targetSdk.isNullOrBlank()) {
              add("SDK ${minSdk ?: "?"} → ${targetSdk ?: "?"}")
            }
          }.joinToString(" • ")
          if (verSdk.isNotBlank()) {
            Text(
              text = verSdk,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        IconButton(
          onClick = onRefresh,
          modifier = Modifier.size(34.dp),
        ) {
          if (isLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
          } else {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Refresh Android identity",
              modifier = Modifier.size(18.dp),
            )
          }
        }
        IconButton(
          onClick = { cardExpanded = !cardExpanded },
          modifier = Modifier.size(34.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = if (cardExpanded) "Collapse app identity" else "Expand app identity",
            modifier = Modifier
              .size(18.dp)
              .rotate(if (cardExpanded) 90f else 0f),
          )
        }
      }

      if (cardExpanded) {
        if (projectInfo != null && projectInfo.isAndroidProject) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable { expandedPaths = !expandedPaths },
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(3.dp),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Namespace: ${projectInfo.namespace.ifBlank { "—" }}",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Icon(
                  imageVector = Icons.Rounded.ChevronRight,
                  contentDescription = if (expandedPaths) "Hide file details" else "Show file details",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .size(16.dp)
                    .rotate(if (expandedPaths) 90f else 0f),
                )
              }
              if (expandedPaths) {
                Spacer(modifier = Modifier.height(2.dp))
                val detailsList = listOfNotNull(
                  projectInfo.gradleBuildPath?.let { "Gradle: $it" },
                  projectInfo.stringsXmlPath?.let { "Strings: $it" },
                  projectInfo.manifestPath?.let { "Manifest: $it" },
                  projectInfo.settingsGradlePath?.let { "Settings: $it" },
                  projectInfo.detectedIconPath?.let { "Icon: $it" },
                )
                detailsList.forEach { line ->
                  Text(
                    text = line,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }

          FilledTonalButton(
            onClick = onOpenEditor,
            enabled = canEditRepo,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(40.dp)
              .testTag("open_app_identity_editor_btn"),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (canEditRepo) "Edit Icon, App Name & Package" else "Read-Only Repository (Fork to Edit)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else if (!isLoading && projectInfo != null && !projectInfo.isAndroidProject) {
          Text(
            text = "No Android Gradle module found in the current branch.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun AppIdentityEditorDialog(
  projectInfo: AndroidRepoProjectInfo,
  branchName: String,
  isSaving: Boolean,
  progressMessage: String,
  onDismiss: () -> Unit,
  onApply: (
    newAppName: String?,
    newApplicationId: String?,
    refactorNamespace: Boolean,
    selectedIconUri: Uri?,
    iconBgArgb: Int,
    addAdaptiveInset: Boolean,
    commitMessage: String,
    triggerBuildAfter: Boolean,
  ) -> Unit,
) {
  val context = LocalContext.current
  var appName by remember(projectInfo.appName) { mutableStateOf(projectInfo.appName) }
  var packageName by remember(projectInfo.applicationId) {
    mutableStateOf(projectInfo.applicationId.ifBlank { projectInfo.namespace })
  }
  var refactorNamespace by remember { mutableStateOf(true) }
  var addAdaptiveInset by remember { mutableStateOf(true) }
  var triggerBuildAfter by remember { mutableStateOf(false) }
  var commitMessage by remember {
    mutableStateOf("Update app icon, name & package ID via GitHub Pro")
  }
  var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

  val initialBgInt = remember(projectInfo.iconBackgroundHex) {
    runCatching { AndroidColor.parseColor(projectInfo.iconBackgroundHex) }
      .getOrDefault(0xFF1D4ED8.toInt())
  }
  var selectedBgArgb by remember(initialBgInt) { mutableIntStateOf(initialBgInt) }

  var squarePreview by remember { mutableStateOf<Bitmap?>(null) }
  var roundPreview by remember { mutableStateOf<Bitmap?>(null) }

  LaunchedEffect(selectedImageUri, selectedBgArgb) {
    val uri = selectedImageUri
    if (uri != null) {
      withContext(Dispatchers.IO) {
        val sq = AndroidApkMetadataReader.buildIconPreviewBitmap(context, uri, selectedBgArgb, roundClip = false)
        val rnd = AndroidApkMetadataReader.buildIconPreviewBitmap(context, uri, selectedBgArgb, roundClip = true)
        squarePreview = sq
        roundPreview = rnd
      }
    } else {
      squarePreview = null
      roundPreview = null
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      selectedImageUri = uri
    }
  }

  val swatchColors = listOf(
    0xFF1D4ED8.toInt(),
    0xFF0F172A.toInt(),
    0xFF047857.toInt(),
    0xFF7C3AED.toInt(),
    0xFFB91C1C.toInt(),
    0xFFEA580C.toInt(),
    0xFF0369A1.toInt(),
    0xFFFFFFFF.toInt(),
  )

  val pkgError = AndroidProjectConfigPatcher.packageNameValidationError(packageName)
  val trimmedName = appName.trim()
  val trimmedPkg = packageName.trim()
  val nameChanged = trimmedName.isNotEmpty() && trimmedName != projectInfo.appName.trim()
  val pkgChanged = trimmedPkg != projectInfo.applicationId.trim() ||
    (refactorNamespace && projectInfo.namespace.isNotBlank() && trimmedPkg != projectInfo.namespace.trim())
  val hasAnyChange = nameChanged || pkgChanged || selectedImageUri != null
  val canSave = !isSaving && trimmedName.isNotEmpty() && pkgError == null && hasAnyChange

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = {
      Column {
        Text("Edit App Icon, Name & Package", fontWeight = FontWeight.Bold)
        Text(
          text = "Commits directly to branch '$branchName'",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      ) {
        // Icon Picker & Live Previews
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              val fallbackBmp = remember(projectInfo.iconPreviewBytes) {
                AndroidApkMetadataReader.decodeBitmapBytes(projectInfo.iconPreviewBytes, 192)
              }
              val sqShow = squarePreview ?: fallbackBmp
              val rndShow = roundPreview ?: fallbackBmp

              // Square preview
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(58.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color(selectedBgArgb)),
              ) {
                if (sqShow != null) {
                  Image(
                    bitmap = sqShow.asImageBitmap(),
                    contentDescription = "Square icon preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(58.dp),
                  )
                } else {
                  Icon(Icons.Rounded.Android, contentDescription = null, tint = Color.White)
                }
              }

              // Round preview
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(58.dp)
                  .clip(CircleShape)
                  .background(Color(selectedBgArgb)),
              ) {
                if (rndShow != null) {
                  Image(
                    bitmap = rndShow.asImageBitmap(),
                    contentDescription = "Round icon preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(58.dp),
                  )
                } else {
                  Icon(Icons.Rounded.Android, contentDescription = null, tint = Color.White)
                }
              }

              FilledTonalButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                  )
                },
                enabled = !isSaving,
                modifier = Modifier
                  .weight(1f)
                  .testTag("pick_app_icon_button"),
              ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (selectedImageUri != null) "Change Icon" else "Pick Icon")
              }
            }

            Text(
              text = "Adaptive Icon Background (${String.format("#%06X", 0xFFFFFF and selectedBgArgb)})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
              swatchColors.forEach { argb ->
                val selected = selectedBgArgb == argb
                Box(
                  modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                      width = if (selected) 3.dp else 1.dp,
                      color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                      shape = CircleShape,
                    )
                    .clickable(enabled = !isSaving) { selectedBgArgb = argb },
                )
              }
            }

            if (selectedImageUri != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Adaptive safe-zone inset (recommended)",
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.weight(1f),
                )
                Switch(
                  checked = addAdaptiveInset,
                  onCheckedChange = { addAdaptiveInset = it },
                  enabled = !isSaving,
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = appName,
          onValueChange = { appName = it },
          label = { Text("App Name (strings.xml & settings)") },
          singleLine = true,
          enabled = !isSaving,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_app_name_input"),
        )

        OutlinedTextField(
          value = packageName,
          onValueChange = { packageName = it.replace(" ", "") },
          label = { Text("Package Name (applicationId)") },
          singleLine = true,
          enabled = !isSaving,
          isError = pkgError != null,
          supportingText = {
            if (pkgError != null) {
              Text(pkgError, color = MaterialTheme.colorScheme.error)
            } else {
              Text("Current: ${projectInfo.applicationId.ifBlank { projectInfo.namespace }}")
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_package_name_input"),
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Refactor full namespace & source folders",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Updates Gradle namespace, Manifest, XMLs, ProGuard, imports & moves code directories",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = refactorNamespace,
            onCheckedChange = { refactorNamespace = it },
            enabled = !isSaving,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Auto-build APK after commit",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Triggers GitHub Actions immediately with the new icon & package",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = triggerBuildAfter,
            onCheckedChange = { triggerBuildAfter = it },
            enabled = !isSaving,
          )
        }

        OutlinedTextField(
          value = commitMessage,
          onValueChange = { commitMessage = it },
          label = { Text("Commit Message") },
          maxLines = 2,
          enabled = !isSaving,
          modifier = Modifier.fillMaxWidth(),
        )

        if (isSaving) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
              text = progressMessage.ifBlank { "Committing updates..." },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmedPkg = packageName.trim()
          val pkgNeedsUpdate = trimmedPkg != projectInfo.applicationId ||
            (refactorNamespace && projectInfo.namespace.isNotBlank() && trimmedPkg != projectInfo.namespace)
          onApply(
            appName.trim().takeIf { it != projectInfo.appName && it.isNotEmpty() },
            trimmedPkg.takeIf { pkgNeedsUpdate },
            refactorNamespace,
            selectedImageUri,
            selectedBgArgb,
            addAdaptiveInset,
            commitMessage.trim(),
            triggerBuildAfter,
          )
        },
        enabled = canSave,
        modifier = Modifier.testTag("commit_app_identity_btn"),
      ) {
        Text(if (isSaving) "Saving..." else "Commit Changes")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        enabled = !isSaving,
      ) {
        Text("Cancel")
      }
    },
  )
}

private fun parseSafeColor(hex: String): Color {
  return runCatching { Color(AndroidColor.parseColor(hex)) }
    .getOrDefault(Color(0xFF1D4ED8))
}
