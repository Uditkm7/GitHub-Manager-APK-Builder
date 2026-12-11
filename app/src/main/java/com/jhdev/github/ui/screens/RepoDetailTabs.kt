package com.jhdev.github.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Commit
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.remote.BranchDto
import com.jhdev.github.data.remote.CommitDetailResponseDto
import com.jhdev.github.data.remote.CommitListItemDto
import com.jhdev.github.data.remote.IssueDto
import com.jhdev.github.data.remote.PullRequestDto
import com.jhdev.github.data.remote.RepoContentDto
import com.jhdev.github.data.remote.RepoHookDto
import com.jhdev.github.ui.components.AnimatedStatCard
import com.jhdev.github.ui.components.ExpandableTextBlock
import com.jhdev.github.ui.components.LanguageDotLabel
import com.jhdev.github.ui.components.StructuredMarkdownView
import com.jhdev.github.ui.components.formatIsoDateShort
import com.jhdev.github.ui.state.RepoDetailUiState
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.languageDotColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepoOverviewTab(
  state: RepoDetailUiState,
  canWrite: Boolean = false,
  canFork: Boolean = canWrite,
  onOpenCodeTab: () -> Unit,
  onDownloadZip: () -> Unit = {},
  onShareZip: () -> Unit = {},
  onForkRepo: () -> Unit = {},
  onSaveOffline: () -> Unit = {},
  onOpenWebDeploy: () -> Unit = {},
  onOpenApkTab: () -> Unit = {},
  onBuildAndInstall: () -> Unit = onOpenApkTab,
  onInstallApk: (java.io.File) -> Unit = {},
) {
  val context = LocalContext.current
  val repo = state.repo
  val readyOverviewApk = state.pendingInstallApkFile ?: state.localApkFiles.firstOrNull { it.exists() }
  var showRawReadme by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      AnimatedStatCard(
        label = "Stars",
        value = (repo?.starsCount ?: 0).toString(),
        modifier = Modifier.weight(1f),
      )
      AnimatedStatCard(
        label = "Forks",
        value = (repo?.forksCount ?: 0).toString(),
        modifier = Modifier.weight(1f),
      )
      AnimatedStatCard(
        label = "Branches",
        value = state.branches.size.toString(),
        modifier = Modifier.weight(1f),
      )
    }

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      FilledTonalButton(
        onClick = onDownloadZip,
        enabled = !state.isBusyAction,
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("overview_download_zip_button"),
      ) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Download ZIP", maxLines = 1)
      }
      OutlinedButton(
        onClick = onShareZip,
        enabled = !state.isBusyAction,
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("overview_share_zip_button"),
      ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Share ZIP", maxLines = 1)
      }
      FilledTonalButton(
        onClick = onSaveOffline,
        enabled = !state.isBusyAction && state.isOnline,
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("overview_save_offline_button"),
      ) {
        Icon(
          imageVector = if (state.isSavedOffline) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (state.isSavedOffline) "Offline Saved" else "Save Offline", maxLines = 1)
      }
      if (readyOverviewApk != null) {
        Button(
          onClick = { onInstallApk(readyOverviewApk) },
          shape = RoundedCornerShape(50),
          modifier = Modifier.testTag("overview_install_apk_button"),
        ) {
          Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Install APK", maxLines = 1)
        }
      }
      if (canWrite) {
        FilledTonalButton(
          onClick = onBuildAndInstall,
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("overview_build_apk_button"),
        ) {
          Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Build & Install", maxLines = 1)
        }
        OutlinedButton(
          onClick = onOpenApkTab,
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("overview_open_apk_ci_button"),
        ) {
          Text("APK & CI", maxLines = 1)
        }
      } else {
        FilledTonalButton(
          onClick = onOpenApkTab,
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("overview_build_apk_button"),
        ) {
          Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("APK & CI", maxLines = 1)
        }
      }
      if (canWrite) {
        OutlinedButton(
          onClick = onOpenWebDeploy,
          enabled = !state.isBusyAction,
          shape = RoundedCornerShape(50),
          modifier = Modifier.testTag("overview_deploy_web_button"),
        ) {
          Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Deploy Web", maxLines = 1)
        }
      }
      if (canFork) {
        Button(
          onClick = onForkRepo,
          enabled = !state.isBusyAction,
          shape = RoundedCornerShape(50),
          modifier = Modifier.testTag("overview_fork_repo_button"),
        ) {
          Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Fork", maxLines = 1)
        }
      }
    }

    if (repo != null && repo.topicsJoined.isNotBlank()) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        repo.topicsJoined.split(",").filter { it.isNotBlank() }.forEach { topic ->
          AssistChip(
            onClick = {},
            label = { Text("#$topic", style = MaterialTheme.typography.labelSmall) },
          )
        }
      }
    }

    if (state.languages.isNotEmpty()) {
      val totalBytes = state.languages.values.sum().coerceAtLeast(1L)
      val sortedLangs = state.languages.entries.sortedByDescending { it.value }
      val displayLangs = if (sortedLangs.size > 5) {
        val top5 = sortedLangs.take(5).map { it.key to it.value }
        val otherBytes = sortedLangs.drop(5).sumOf { it.value }
        top5 + ("Other" to otherBytes)
      } else {
        sortedLangs.map { it.key to it.value }
      }

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Text("Languages Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(10.dp)
              .clip(RoundedCornerShape(50)),
          ) {
            displayLangs.forEach { (lang, bytes) ->
              val fraction = (bytes.toFloat() / totalBytes.toFloat()).coerceAtLeast(0.03f)
              Box(
                modifier = Modifier
                  .weight(fraction)
                  .height(10.dp)
                  .background(languageDotColor(lang)),
              )
            }
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            displayLangs.forEach { (lang, bytes) ->
              val pct = "%.1f".format((bytes * 100.0) / totalBytes)
              LanguageDotLabel(
                language = lang,
                displayText = "$lang $pct%",
              )
            }
          }
        }
      }
    }

    if (state.collaborators.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Text(
            text = "Collaborators (${state.collaborators.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
          ) {
            state.collaborators.take(12).forEach { collab ->
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                ) {
                  if (!collab.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                      model = collab.avatarUrl,
                      contentDescription = collab.login,
                      modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                  }
                  Text(
                    text = "@${collab.login}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                  )
                }
              }
            }
          }
        }
      }
    }

    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("README.md", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (state.readmeText.isNotBlank()) {
              FilterChip(
                selected = !showRawReadme,
                onClick = { showRawReadme = !showRawReadme },
                shape = RoundedCornerShape(50),
                label = { Text(if (showRawReadme) "Raw" else "Formatted", style = MaterialTheme.typography.labelSmall) },
              )
            }
            TextButton(onClick = onOpenCodeTab) {
              Text("Files")
            }
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (state.readmeText.isBlank()) {
          Text(
            text = "No README found on branch '${state.selectedBranch}'. Switch to the Code tab to create one.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else if (showRawReadme) {
          SelectionContainer {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(12.dp),
            ) {
              Text(
                text = state.readmeText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        } else {
          StructuredMarkdownView(
            markdown = state.readmeText,
            onOpenUrl = { rawUrl ->
              val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                rawUrl
              } else {
                "https://github.com/${state.owner}/${state.repoName}/blob/${state.selectedBranch}/${rawUrl.trimStart('/')}"
              }
              runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
              }
            },
          )
        }
      }
    }
  }
}

@Composable
fun RepoCodeTab(
  state: RepoDetailUiState,
  canEdit: Boolean,
  onNavigateFolder: (String) -> Unit,
  onNavigateUp: () -> Unit,
  onOpenFile: (String) -> Unit,
  onNewFileClick: () -> Unit,
  onImportZipIntoBranchClick: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
      ) {
        if (state.currentPath.isNotEmpty()) {
          IconButton(onClick = onNavigateUp, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up folder")
          }
        }
        AssistChip(
          onClick = { onNavigateFolder("") },
          label = { Text(state.repoName, fontFamily = JetBrainsMonoFamily) },
        )
        val parts = state.currentPath.split("/").filter { it.isNotEmpty() }
        var accumulated = ""
        parts.forEach { part ->
          accumulated = if (accumulated.isEmpty()) part else "$accumulated/$part"
          val targetPath = accumulated
          Text(" / ", color = MaterialTheme.colorScheme.onSurfaceVariant)
          AssistChip(
            onClick = { onNavigateFolder(targetPath) },
            label = { Text(part, fontFamily = JetBrainsMonoFamily) },
          )
        }
      }
    }

    if (canEdit) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = onNewFileClick,
          modifier = Modifier
            .weight(1f)
            .testTag("new_file_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("New File")
        }
        OutlinedButton(
          onClick = onImportZipIntoBranchClick,
          modifier = Modifier
            .weight(1f)
            .testTag("merge_zip_branch_button"),
        ) {
          Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Merge ZIP")
        }
      }
    }

    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
      if (state.files.isEmpty()) {
        Text(
          text = "Empty directory on '${state.selectedBranch}'. Create a file or merge a ZIP archive.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(18.dp),
        )
      } else {
        Column {
          state.files.forEachIndexed { idx, item ->
            FileRowItem(
              item = item,
              onClick = {
                if (item.type == "dir") onNavigateFolder(item.path) else onOpenFile(item.path)
              },
            )
            if (idx < state.files.lastIndex) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(1.dp)
                  .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FileRowItem(
  item: RepoContentDto,
  onClick: () -> Unit,
) {
  val isDir = item.type == "dir"
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 12.dp)
      .testTag("file_row_${item.name}"),
  ) {
    Icon(
      imageVector = if (isDir) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
      contentDescription = if (isDir) "Folder" else "File",
      tint = if (isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(22.dp),
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = item.name,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
      fontFamily = JetBrainsMonoFamily,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (!isDir && item.size > 0) {
      Text(
        text = "${(item.size / 1024.0).let { if (it < 1) "${item.size} B" else "${"%.1f".format(it)} KB" }}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun RepoCommitsTab(
  commits: List<CommitListItemDto>,
  isLoadingDiff: Boolean = false,
  onSelectCommit: (sha: String) -> Unit = {},
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (isLoadingDiff) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 4.dp),
      ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text("Loading commit diff...", style = MaterialTheme.typography.labelMedium)
      }
    }
    if (commits.isEmpty()) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "No commits found on this branch yet.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(18.dp),
        )
      }
    } else {
      commits.forEach { commit ->
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .clickable { onSelectCommit(commit.sha) },
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(14.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Commit,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              SelectionContainer {
                Column {
                  ExpandableTextBlock(
                    text = commit.commit.message.trim(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    collapsedLines = 2,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = "${commit.commit.author?.name ?: commit.author?.login ?: "Unknown"} • ${formatIsoDateShort(commit.commit.author?.date)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                      Text(
                        text = commit.sha.take(7),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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
  }
}

@Composable
fun CommitDiffDialog(
  detail: CommitDetailResponseDto,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      SelectionContainer {
        Column {
          Text(
            text = detail.commit.message.lineSequence().firstOrNull().orEmpty().ifBlank { "Commit Details" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${detail.sha.take(7)} • ${detail.commit.author?.name.orEmpty()}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    },
    text = {
      SelectionContainer {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .heightIn(max = 440.dp)
            .verticalScroll(rememberScrollState()),
        ) {
          detail.stats?.let { stats ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Surface(shape = RoundedCornerShape(50), color = SyncActiveColor.copy(alpha = 0.16f)) {
                Text(
                  text = "+${stats.additions}",
                  style = MaterialTheme.typography.labelMedium,
                  fontFamily = JetBrainsMonoFamily,
                  color = SyncActiveColor,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
              Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                Text(
                  text = "-${stats.deletions}",
                  style = MaterialTheme.typography.labelMedium,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
              Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                  text = "${detail.files.size} files",
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }
          }

          detail.files.forEach { f ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Row(
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = f.filename,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Text(
                    text = "+${f.additions}/-${f.deletions}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                if (!f.patch.isNullOrBlank()) {
                  Spacer(modifier = Modifier.height(6.dp))
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(rememberScrollState()),
                  ) {
                    f.patch.lineSequence().take(60).forEach { line ->
                      val bg = when {
                        line.startsWith("+") && !line.startsWith("+++") -> SyncActiveColor.copy(alpha = 0.14f)
                        line.startsWith("-") && !line.startsWith("---") -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        line.startsWith("@@") -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else -> Color.Transparent
                      }
                      Text(
                        text = line.ifEmpty { " " },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                          .fillMaxWidth()
                          .background(bg)
                          .padding(horizontal = 4.dp, vertical = 1.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
fun RepoIssuesTab(
  issues: List<IssueDto>,
  pullRequests: List<PullRequestDto>,
  branches: List<BranchDto>,
  defaultBranch: String,
  filterState: String,
  canEdit: Boolean,
  onSelectFilter: (String) -> Unit,
  onCreateIssue: (title: String, body: String) -> Unit,
  onToggleIssueState: (IssueDto) -> Unit,
  onCreatePullRequest: (title: String, headBranch: String, baseBranch: String, body: String) -> Unit,
  onMergePullRequest: (pullNumber: Int, mergeMethod: String) -> Unit,
) {
  var showNewIssue by remember { mutableStateOf(false) }
  var showNewPr by remember { mutableStateOf(false) }
  var prToMerge by remember { mutableStateOf<PullRequestDto?>(null) }
  var selectedIssue by remember { mutableStateOf<IssueDto?>(null) }
  var sectionFilter by remember { mutableStateOf("all") } // all, issues, prs

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
    ) {
      FilterChip(
        selected = sectionFilter == "all",
        onClick = { sectionFilter = "all" },
        shape = RoundedCornerShape(50),
        label = { Text("All (${issues.size + pullRequests.size})", maxLines = 1) },
      )
      FilterChip(
        selected = sectionFilter == "issues",
        onClick = { sectionFilter = "issues" },
        shape = RoundedCornerShape(50),
        label = { Text("Issues (${issues.size})", maxLines = 1) },
      )
      FilterChip(
        selected = sectionFilter == "prs",
        onClick = { sectionFilter = "prs" },
        shape = RoundedCornerShape(50),
        label = { Text("PRs (${pullRequests.size})", maxLines = 1) },
      )
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      FilterChip(
        selected = filterState == "open",
        onClick = { onSelectFilter("open") },
        shape = RoundedCornerShape(50),
        label = { Text("Open", maxLines = 1) },
      )
      FilterChip(
        selected = filterState == "closed",
        onClick = { onSelectFilter("closed") },
        shape = RoundedCornerShape(50),
        label = { Text("Closed", maxLines = 1) },
      )
    }

    if (canEdit) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = { showNewIssue = true },
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .weight(1f)
            .testTag("new_issue_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("New Issue", maxLines = 1)
        }
        OutlinedButton(
          onClick = { showNewPr = true },
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .weight(1f)
            .testTag("new_pr_button"),
        ) {
          Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("New PR", maxLines = 1)
        }
      }
    }

    if (sectionFilter == "all" || sectionFilter == "issues") {
      Text(
        text = "Issues (${issues.size})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      if (issues.isEmpty()) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "No $filterState issues.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        issues.forEach { issue ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
              .clickable { selectedIssue = issue },
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  imageVector = if (issue.state == "open") Icons.Rounded.BugReport else Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = if (issue.state == "open") SyncActiveColor else MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  SelectionContainer {
                    Column {
                      Text(
                        text = "#${issue.number} ${issue.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = "by @${issue.user?.login ?: "user"} • ${formatIsoDateShort(issue.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      if (!issue.body.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        ExpandableTextBlock(
                          text = issue.body.trim(),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          collapsedLines = 2,
                        )
                      }
                    }
                  }
                }
                if (canEdit) {
                  TextButton(onClick = { onToggleIssueState(issue) }) {
                    Text(if (issue.state == "open") "Close" else "Reopen", maxLines = 1)
                  }
                }
              }
              if (issue.labels.isNotEmpty()) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                  issue.labels.forEach { label ->
                    Surface(
                      shape = RoundedCornerShape(50),
                      color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                      Text(
                        text = label.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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

    if (sectionFilter == "all" || sectionFilter == "prs") {
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "${filterState.replaceFirstChar { it.uppercase() }} Pull Requests (${pullRequests.size})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      if (pullRequests.isEmpty()) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "No $filterState pull requests.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        pullRequests.forEach { pr ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  imageVector = Icons.Rounded.MergeType,
                  contentDescription = null,
                  tint = if (pr.state == "open") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                  modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  SelectionContainer {
                    Column {
                      Text(
                        text = "#${pr.number} ${pr.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = "${pr.head?.ref.orEmpty()} -> ${pr.base?.ref.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Text(
                        text = "by @${pr.user?.login ?: "user"} • ${formatIsoDateShort(pr.createdAt)}" +
                          if (pr.draft) " • Draft" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      if (!pr.body.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        ExpandableTextBlock(
                          text = pr.body.trim(),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          collapsedLines = 2,
                        )
                      }
                    }
                  }
                }
                if (canEdit && pr.state == "open" && !pr.draft) {
                  Button(
                    onClick = { prToMerge = pr },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("merge_pr_${pr.number}"),
                  ) {
                    Text("Merge", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  selectedIssue?.let { issue ->
    AlertDialog(
      onDismissRequest = { selectedIssue = null },
      title = {
        SelectionContainer {
          Text("#${issue.number} ${issue.title}")
        }
      },
      text = {
        SelectionContainer {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()),
          ) {
            Text(
              text = "Opened by @${issue.user?.login ?: "user"} • ${formatIsoDateShort(issue.createdAt)} • ${issue.state.uppercase()}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider()
            Text(
              text = issue.body?.ifBlank { "No description provided." } ?: "No description provided.",
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      },
      confirmButton = {
        if (canEdit) {
          Button(
            onClick = {
              selectedIssue = null
              onToggleIssueState(issue)
            },
          ) {
            Text(if (issue.state == "open") "Close Issue" else "Reopen Issue")
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { selectedIssue = null }) { Text("Close") }
      },
    )
  }

  if (showNewIssue) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showNewIssue = false },
      title = { Text("Create Issue") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Details (optional)") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showNewIssue = false
            onCreateIssue(title, body)
          },
          enabled = title.isNotBlank(),
        ) {
          Text("Submit")
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewIssue = false }) { Text("Cancel") }
      },
    )
  }

  if (showNewPr) {
    val firstHead = branches.firstOrNull { it.name != defaultBranch }?.name ?: defaultBranch
    var title by remember { mutableStateOf("") }
    var headBranch by remember { mutableStateOf(firstHead) }
    var baseBranch by remember { mutableStateOf(defaultBranch) }
    var body by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showNewPr = false },
      title = { Text("Open Pull Request") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("PR Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = headBranch,
            onValueChange = { headBranch = it },
            label = { Text("From branch (head)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = baseBranch,
            onValueChange = { baseBranch = it },
            label = { Text("Into branch (base)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Description (optional)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showNewPr = false
            onCreatePullRequest(title, headBranch, baseBranch, body)
          },
          enabled = title.isNotBlank() && headBranch.isNotBlank() && baseBranch.isNotBlank() && headBranch != baseBranch,
        ) { Text("Create PR") }
      },
      dismissButton = {
        TextButton(onClick = { showNewPr = false }) { Text("Cancel") }
      },
    )
  }

  prToMerge?.let { pr ->
    var mergeMethod by remember { mutableStateOf("merge") }
    AlertDialog(
      onDismissRequest = { prToMerge = null },
      title = { Text("Merge PR #${pr.number}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "${pr.head?.ref.orEmpty()} -> ${pr.base?.ref.orEmpty()}",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("merge", "squash", "rebase").forEach { method ->
              FilterChip(
                selected = mergeMethod == method,
                onClick = { mergeMethod = method },
                label = { Text(method.replaceFirstChar { it.uppercase() }) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            prToMerge = null
            onMergePullRequest(pr.number, mergeMethod)
          },
        ) { Text("Confirm Merge") }
      },
      dismissButton = {
        TextButton(onClick = { prToMerge = null }) { Text("Cancel") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepoSettingsTab(
  repo: CachedRepoEntity?,
  canEdit: Boolean,
  isBusy: Boolean,
  onSaveSettings: (
    newName: String,
    description: String,
    homepage: String,
    isPrivate: Boolean,
    defaultBranch: String,
    archived: Boolean,
    hasIssues: Boolean,
    hasWiki: Boolean,
    topicsRaw: String,
  ) -> Unit,
  onExportZip: () -> Unit,
  onShareZip: () -> Unit,
  onRequestDeleteRepo: () -> Unit,
  hooks: List<RepoHookDto> = emptyList(),
  isLoadingHooks: Boolean = false,
  hooksNotice: String? = null,
  onLoadHooks: () -> Unit = {},
  onCreateHook: (payloadUrl: String, events: List<String>) -> Unit = { _, _ -> },
  onPingHook: (Long) -> Unit = {},
  onDeleteHook: (Long) -> Unit = {},
) {
  if (repo == null) return

  var name by remember(repo.fullName) { mutableStateOf(repo.name) }
  var description by remember(repo.fullName, repo.description) { mutableStateOf(repo.description) }
  var homepage by remember(repo.fullName, repo.homepage) { mutableStateOf(repo.homepage) }
  var defaultBranch by remember(repo.fullName, repo.defaultBranch) { mutableStateOf(repo.defaultBranch) }
  var topics by remember(repo.fullName, repo.topicsJoined) { mutableStateOf(repo.topicsJoined) }
  var isPrivate by remember(repo.fullName, repo.isPrivate) { mutableStateOf(repo.isPrivate) }
  var archived by remember(repo.fullName, repo.isArchived) { mutableStateOf(repo.isArchived) }
  var hasIssues by remember(repo.fullName, repo.hasIssues) { mutableStateOf(repo.hasIssues) }
  var hasWiki by remember(repo.fullName, repo.hasWiki) { mutableStateOf(repo.hasWiki) }
  var showAddWebhookDialog by remember { mutableStateOf(false) }

  LaunchedEffect(repo.fullName, canEdit, repo.canAdmin) {
    if (canEdit && repo.canAdmin && hooks.isEmpty() && !isLoadingHooks && hooksNotice == null) {
      onLoadHooks()
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(16.dp),
      ) {
        Text("Export Archive", style = MaterialTheme.typography.titleMedium)
        Text(
          text = "Download or share a complete .zip snapshot of this repository.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = onExportZip,
            enabled = !isBusy,
            modifier = Modifier
              .weight(1f)
              .testTag("export_repo_zip_button"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save ZIP")
          }
          OutlinedButton(
            onClick = onShareZip,
            enabled = !isBusy,
            modifier = Modifier
              .weight(1f)
              .testTag("share_repo_zip_button"),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Share ZIP")
          }
        }
      }
    }

    if (canEdit && repo.canAdmin) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Text("Edit Repository Details", style = MaterialTheme.typography.titleMedium)
          OutlinedTextField(
            value = name,
            onValueChange = { name = it.replace(" ", "-") },
            label = { Text("Repository Name") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("edit_repo_name_input"),
          )
          OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            maxLines = 3,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("edit_repo_desc_input"),
          )
          OutlinedTextField(
            value = homepage,
            onValueChange = { homepage = it },
            label = { Text("Homepage URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = defaultBranch,
            onValueChange = { defaultBranch = it },
            label = { Text("Default Branch") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = topics,
            onValueChange = { topics = it },
            label = { Text("Topics (comma-separated)") },
            placeholder = { Text("android, kotlin, jetpack-compose") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          SettingsToggleRow("Private Repository", isPrivate) { isPrivate = it }
          SettingsToggleRow("Enable Issues", hasIssues) { hasIssues = it }
          SettingsToggleRow("Enable Wiki", hasWiki) { hasWiki = it }
          SettingsToggleRow("Archive Repository (Read-only)", archived) { archived = it }

          Button(
            onClick = {
              onSaveSettings(
                name,
                description,
                homepage,
                isPrivate,
                defaultBranch,
                archived,
                hasIssues,
                hasWiki,
                topics,
              )
            },
            enabled = !isBusy && name.isNotBlank(),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("save_repo_settings_button"),
          ) {
            Text("Save Changes to GitHub")
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("Repository Webhooks", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Trigger external CI/CD or URLs on GitHub events (admin:repo_hook)",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(onClick = onLoadHooks, enabled = !isLoadingHooks) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh webhooks")
              }
              FilledTonalButton(
                onClick = { showAddWebhookDialog = true },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                  .height(34.dp)
                  .testTag("add_webhook_button"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add", style = MaterialTheme.typography.labelSmall)
              }
            }
          }

          if (isLoadingHooks) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Text("Loading webhooks...", style = MaterialTheme.typography.bodySmall)
            }
          } else if (!hooksNotice.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = hooksNotice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(10.dp),
              )
            }
          } else if (hooks.isEmpty()) {
            Text(
              text = "No webhooks configured for this repository.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            hooks.forEach { hook ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = hook.config.url.ifBlank { hook.name },
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      fontFamily = JetBrainsMonoFamily,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${if (hook.active) "Active" else "Paused"} • ${hook.events.joinToString(", ").ifBlank { "push" }}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  IconButton(onClick = { onPingHook(hook.id) }, enabled = !isBusy) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Rounded.Send,
                      contentDescription = "Ping webhook",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  IconButton(onClick = { onDeleteHook(hook.id) }, enabled = !isBusy) {
                    Icon(
                      imageVector = Icons.Rounded.DeleteOutline,
                      contentDescription = "Delete webhook",
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), MaterialTheme.shapes.large),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Archive,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Danger Zone",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.error,
              fontWeight = FontWeight.Bold,
            )
          }
          Text(
            text = "Permanently delete ${repo.fullName} from GitHub. Requires the 'delete_repo' token scope.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
          )
          Button(
            onClick = onRequestDeleteRepo,
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("danger_delete_repo_button"),
          ) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Delete Repository")
          }
        }
      }
    }
  }

  if (showAddWebhookDialog) {
    var payloadUrl by remember { mutableStateOf("https://") }
    var selectedEvents by remember { mutableStateOf(setOf("push")) }
    val eventChoices = listOf("push", "pull_request", "issues", "release", "workflow_run")
    AlertDialog(
      onDismissRequest = { showAddWebhookDialog = false },
      title = { Text("Add Repository Webhook") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = payloadUrl,
            onValueChange = { payloadUrl = it },
            label = { Text("Payload URL") },
            placeholder = { Text("https://example.com/webhook") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("webhook_url_input"),
          )
          Text("Trigger Events", style = MaterialTheme.typography.labelMedium)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            eventChoices.forEach { evt ->
              val isSelected = evt in selectedEvents
              FilterChip(
                selected = isSelected,
                onClick = {
                  selectedEvents = if (isSelected && selectedEvents.size > 1) {
                    selectedEvents - evt
                  } else {
                    selectedEvents + evt
                  }
                },
                label = { Text(evt) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showAddWebhookDialog = false
            onCreateHook(payloadUrl.trim(), selectedEvents.toList())
          },
          enabled = payloadUrl.trim().startsWith("http") && payloadUrl.trim().length > 10,
          modifier = Modifier.testTag("confirm_add_webhook_button"),
        ) {
          Text("Create Webhook")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddWebhookDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SettingsToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
