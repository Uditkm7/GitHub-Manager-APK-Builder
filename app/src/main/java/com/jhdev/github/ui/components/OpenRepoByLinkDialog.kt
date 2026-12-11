package com.jhdev.github.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.util.GitHubUrlParser
import com.jhdev.github.util.ParsedGitHubRepo

@Composable
fun OpenRepoByLinkDialog(
  initialInput: String = "",
  onOpenParsedRepo: (ParsedGitHubRepo) -> Unit,
  onDownloadZip: ((ParsedGitHubRepo) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  var input by remember(initialInput) { mutableStateOf(initialInput) }
  val parsed = remember(input) { GitHubUrlParser.extractFirstUrlOrRepoFromText(input) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.Link,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Open Repository by Link")
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Paste any GitHub URL, /tree/branch, /blob/file, git@github.com, or owner/repo.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = input,
          onValueChange = { input = it },
          label = { Text("GitHub Repo Link or owner/repo") },
          placeholder = { Text("https://github.com/owner/repo") },
          singleLine = true,
          trailingIcon = {
            IconButton(
              onClick = {
                val clip = clipboard.getText()?.text?.trim().orEmpty()
                if (clip.isNotEmpty()) {
                  input = clip
                }
              },
              modifier = Modifier.testTag("paste_repo_link_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.ContentPaste,
                contentDescription = "Paste link from clipboard",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("open_repo_link_input"),
        )

        AnimatedVisibility(visible = parsed != null) {
          parsed?.let { target ->
            val targetSection = when (target.detailTab) {
              1 -> if (target.filePath != null) "File: ${target.filePath}" else if (target.folderPath != null) "Folder: ${target.folderPath}" else "Code Browser"
              2 -> "Commits"
              3 -> "Issues & PRs"
              4 -> "Actions & APK"
              5 -> "Releases"
              6 -> "Settings"
              else -> "Overview"
            }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(12.dp),
              ) {
                Text(
                  text = target.fullName,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = buildString {
                    append("Section: $targetSection")
                    if (!target.branch.isNullOrBlank()) {
                      append(" • Branch: ${target.branch}")
                    }
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (onDownloadZip != null) {
                  Spacer(modifier = Modifier.height(4.dp))
                  OutlinedButton(
                    onClick = {
                      onDismiss()
                      onDownloadZip(target)
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp),
                  ) {
                    Text("Download ZIP Instead", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
          }
        }

        if (input.isNotBlank() && parsed == null) {
          Text(
            text = "Could not detect a valid GitHub repository link yet.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val target = parsed ?: return@Button
          onDismiss()
          onOpenParsedRepo(target)
        },
        enabled = parsed != null,
        modifier = Modifier.testTag("confirm_open_repo_link_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Open Repo")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
