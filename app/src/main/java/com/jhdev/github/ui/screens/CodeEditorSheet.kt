package com.jhdev.github.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhdev.github.ui.state.OpenFileState
import com.jhdev.github.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditorDialog(
  file: OpenFileState,
  branch: String,
  canEdit: Boolean,
  isBusy: Boolean,
  directDeleteEnabled: Boolean = false,
  onDeployHtml: ((fileName: String, content: String) -> Unit)? = null,
  onClose: () -> Unit,
  onCommit: (updatedContent: String, commitMessage: String) -> Unit,
  onDeleteFile: (commitMessage: String) -> Unit,
) {
  var isEditing by remember(file.path, file.isNewFile) { mutableStateOf(file.isNewFile) }
  var editedText by remember(file.path, file.content) { mutableStateOf(file.content) }
  var commitMessage by remember(file.path, file.isNewFile) {
    mutableStateOf(if (file.isNewFile) "Create ${file.path}" else "Update ${file.path}")
  }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var zoomScale by remember(file.path) { mutableFloatStateOf(1f) }

  val isHtmlFile = remember(file.path) {
    val lower = file.path.lowercase()
    lower.endsWith(".html") || lower.endsWith(".htm")
  }

  BackHandler { onClose() }

  Dialog(
    onDismissRequest = onClose,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding(),
      topBar = {
        TopAppBar(
          navigationIcon = {
            IconButton(onClick = onClose, modifier = Modifier.testTag("close_editor_button")) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close file")
            }
          },
          title = {
            Column {
              Text(
                text = file.path.substringAfterLast('/'),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "$branch • ${file.path}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
          actions = {
            if (isHtmlFile && canEdit && onDeployHtml != null) {
              FilledTonalButton(
                onClick = { onDeployHtml(file.path.substringAfterLast('/'), editedText) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .height(34.dp)
                  .padding(end = 4.dp)
                  .testTag("editor_deploy_html_button"),
              ) {
                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Deploy", style = MaterialTheme.typography.labelSmall)
              }
            }
            if (canEdit && !file.isNewFile) {
              IconButton(
                onClick = { showDeleteConfirm = true },
                enabled = !isBusy,
                modifier = Modifier.testTag("delete_file_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = "Delete file",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
            if (canEdit) {
              IconButton(
                onClick = { isEditing = !isEditing },
                modifier = Modifier.testTag("toggle_edit_mode_button"),
              ) {
                Icon(
                  imageVector = if (isEditing) Icons.Rounded.Visibility else Icons.Rounded.Edit,
                  contentDescription = if (isEditing) "Preview mode" else "Edit file",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          },
        )
      },
      bottomBar = {
        if (canEdit && isEditing) {
          Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              OutlinedTextField(
                value = commitMessage,
                onValueChange = { commitMessage = it },
                label = { Text("Commit message") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("commit_message_input"),
              )
              Button(
                onClick = { onCommit(editedText, commitMessage) },
                enabled = !isBusy && (file.isNewFile || editedText != file.content),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("commit_file_button"),
              ) {
                if (isBusy) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Commit to $branch")
                }
              }
            }
          }
        }
      },
    ) { innerPadding ->
      if (isEditing) {
        OutlinedTextField(
          value = editedText,
          onValueChange = { editedText = it },
          textStyle = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontSize = (13f * zoomScale.coerceIn(0.8f, 2f)).sp,
            lineHeight = (20f * zoomScale.coerceIn(0.8f, 2f)).sp,
            color = MaterialTheme.colorScheme.onSurface,
          ),
          placeholder = { Text("Write code or markdown here...", fontFamily = JetBrainsMonoFamily) },
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(12.dp)
            .testTag("code_editor_textfield"),
        )
      } else {
        val lines = remember(editedText) { editedText.split("\n") }
        val fontSp = (13f * zoomScale).sp
        val lineNumSp = (11.5f * zoomScale).sp
        val lineHeightSp = (19.5f * zoomScale).sp

        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
              Text(
                text = "Pinch with 2 fingers to zoom",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                IconButton(
                  onClick = { zoomScale = (zoomScale - 0.15f).coerceIn(0.6f, 3.0f) },
                  modifier = Modifier.size(30.dp),
                ) {
                  Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(16.dp))
                }
                Text(
                  text = "${(zoomScale * 100).toInt()}%",
                  style = MaterialTheme.typography.labelMedium,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                  onClick = { zoomScale = (zoomScale + 0.15f).coerceIn(0.6f, 3.0f) },
                  modifier = Modifier.size(30.dp),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(16.dp))
                }
                if (zoomScale != 1f) {
                  TextButton(
                    onClick = { zoomScale = 1f },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp),
                  ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceContainerLowest)
              .pointerInput(Unit) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false)
                  do {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                      val zoom = event.calculateZoom()
                      if (zoom != 1f) {
                        zoomScale = (zoomScale * zoom).coerceIn(0.6f, 3.0f)
                        event.changes.forEach { it.consume() }
                      }
                    }
                  } while (event.changes.any { it.pressed })
                }
              }
              .verticalScroll(rememberScrollState())
              .horizontalScroll(rememberScrollState())
              .padding(14.dp),
          ) {
            SelectionContainer {
              Column {
                lines.forEachIndexed { idx, line ->
                  Row(verticalAlignment = Alignment.Top) {
                    Text(
                      text = (idx + 1).toString().padStart(4, ' '),
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = lineNumSp,
                      lineHeight = lineHeightSp,
                      color = MaterialTheme.colorScheme.outline,
                      modifier = Modifier.padding(end = (12f * zoomScale).dp),
                    )
                    Text(
                      text = line.ifEmpty { " " },
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = fontSp,
                      lineHeight = lineHeightSp,
                      color = MaterialTheme.colorScheme.onSurface,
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

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text(if (directDeleteEnabled) "Quick Delete File?" else "Delete File?") },
      text = {
        Text(
          "Commit deletion of ${file.path} on branch '$branch'?" +
            if (directDeleteEnabled) "\n\n(Quick Confirm enabled in Settings)" else "",
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDeleteFile("Delete ${file.path} via GitHub Pro")
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("Cancel")
        }
      },
    )
  }
}
