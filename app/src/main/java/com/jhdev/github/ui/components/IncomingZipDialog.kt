package com.jhdev.github.ui.components

import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.ui.theme.JetBrainsMonoFamily

data class IncomingZipPayload(
  val uri: Uri,
  val displayName: String,
  val sizeBytes: Long,
  val nonce: Long = System.nanoTime(),
)

@Composable
fun IncomingZipActionDialog(
  payload: IncomingZipPayload,
  repos: List<CachedRepoEntity>,
  canWrite: Boolean,
  onRequireSignIn: () -> Unit,
  onCreateNewRepoFromZip: (zipUri: Uri, repoName: String, desc: String, isPrivate: Boolean, commitMsg: String) -> Unit,
  onMergeZipIntoExistingRepo: (zipUri: Uri, owner: String, repo: String, branch: String, commitMsg: String) -> Unit,
  onDeployZipAsWebsite: (zipUri: Uri) -> Unit,
  onDismiss: () -> Unit,
) {
  val writableRepos = remember(repos) { repos.filter { it.canPush } }
  val suggestedRepoName = remember(payload.displayName) {
    payload.displayName
      .substringBeforeLast('.')
      .replace(Regex("[^A-Za-z0-9._-]"), "-")
      .trim('-')
      .ifBlank { "imported-project" }
  }

  var mode by remember { mutableIntStateOf(0) } // 0 = New Repo, 1 = Merge Existing, 2 = Web Deploy
  var newRepoName by remember(suggestedRepoName) { mutableStateOf(suggestedRepoName) }
  var description by remember { mutableStateOf("Imported ZIP archive via GitHub Pro") }
  var isPrivate by remember { mutableStateOf(false) }
  var commitMsg by remember { mutableStateOf("Import project archive") }

  var selectedRepo by remember(writableRepos) { mutableStateOf(writableRepos.firstOrNull()) }
  var targetBranch by remember(selectedRepo) { mutableStateOf(selectedRepo?.defaultBranch?.ifBlank { "main" } ?: "main") }
  var showRepoDropdown by remember { mutableStateOf(false) }

  val sizeLabel = remember(payload.sizeBytes) {
    val kb = payload.sizeBytes / 1024.0
    when {
      kb < 1.0 -> "${payload.sizeBytes} B"
      kb < 1024.0 -> "${"%.1f".format(kb)} KB"
      else -> "${"%.2f".format(kb / 1024.0)} MB"
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Text("ZIP Archive Received", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            text = "${payload.displayName} • $sizeLabel",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        if (!canWrite) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Sign in with a GitHub Token to upload or deploy this ZIP archive to GitHub.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        } else {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            FilterChip(
              selected = mode == 0,
              onClick = { mode = 0 },
              shape = RoundedCornerShape(50),
              leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text("New Repo") },
            )
            FilterChip(
              selected = mode == 1,
              onClick = { mode = 1 },
              enabled = writableRepos.isNotEmpty(),
              shape = RoundedCornerShape(50),
              leadingIcon = { Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text("Existing Repo") },
            )
            FilterChip(
              selected = mode == 2,
              onClick = { mode = 2 },
              shape = RoundedCornerShape(50),
              leadingIcon = { Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text("Web Deploy") },
            )
          }

          when (mode) {
            0 -> {
              OutlinedTextField(
                value = newRepoName,
                onValueChange = { newRepoName = it.replace(" ", "-") },
                label = { Text("New Repository Name") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("incoming_zip_new_repo_input"),
              )
              OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = commitMsg,
                onValueChange = { commitMsg = it },
                label = { Text("Commit Message") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("Private Repository", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
              }
            }

            1 -> {
              Text(
                text = "Upload all ZIP files into a repository branch:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Box {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerLow,
                  modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = writableRepos.isNotEmpty()) { showRepoDropdown = true }
                    .padding(14.dp),
                ) {
                  Text(
                    text = selectedRepo?.fullName ?: "Select Repository",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMonoFamily,
                  )
                }
                DropdownMenu(
                  expanded = showRepoDropdown,
                  onDismissRequest = { showRepoDropdown = false },
                ) {
                  writableRepos.forEach { repo ->
                    DropdownMenuItem(
                      text = { Text(repo.fullName, fontFamily = JetBrainsMonoFamily) },
                      onClick = {
                        selectedRepo = repo
                        targetBranch = repo.defaultBranch.ifBlank { "main" }
                        showRepoDropdown = false
                      },
                    )
                  }
                }
              }
              OutlinedTextField(
                value = targetBranch,
                onValueChange = { targetBranch = it },
                label = { Text("Target Branch") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = commitMsg,
                onValueChange = { commitMsg = it },
                label = { Text("Commit Message") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }

            else -> {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Opens Web & HTML Deployer with '${payload.displayName}' pre-loaded so you can publish a live GitHub Pages URL in 1 tap.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (!canWrite) {
        Button(
          onClick = {
            onRequireSignIn()
          },
        ) {
          Text("Sign In to Upload")
        }
      } else {
        Button(
          onClick = {
            when (mode) {
              0 -> onCreateNewRepoFromZip(payload.uri, newRepoName, description, isPrivate, commitMsg)
              1 -> {
                val target = selectedRepo ?: return@Button
                onMergeZipIntoExistingRepo(payload.uri, target.ownerLogin, target.name, targetBranch.ifBlank { "main" }, commitMsg)
              }
              else -> onDeployZipAsWebsite(payload.uri)
            }
            onDismiss()
          },
          enabled = when (mode) {
            0 -> newRepoName.isNotBlank()
            1 -> selectedRepo != null && targetBranch.isNotBlank()
            else -> true
          },
          modifier = Modifier.testTag("confirm_incoming_zip_action"),
        ) {
          Text(
            when (mode) {
              0 -> "Create & Upload"
              1 -> "Merge into Repo"
              else -> "Open Web Deployer"
            },
          )
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Dismiss")
      }
    },
  )
}
