package com.jhdev.github.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.sync.TransferActionKind
import com.jhdev.github.sync.TransferDestination
import com.jhdev.github.ui.components.ExpandableTextBlock
import com.jhdev.github.ui.components.SyncPulsePill
import com.jhdev.github.ui.components.TransferProgressBanner
import com.jhdev.github.ui.components.formatShortTime
import com.jhdev.github.ui.components.rememberNotificationPermissionRunner
import com.jhdev.github.ui.state.MainUiState
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferHubScreen(
  state: MainUiState,
  onSyncNow: () -> Unit,
  onImportZipAsNewRepo: (zipUri: Uri, repoName: String, desc: String, isPrivate: Boolean, commitMsg: String) -> Unit,
  onExportRepoZip: (owner: String, repo: String, branch: String, uri: Uri) -> Unit,
  onExportPortfolioJson: (Uri) -> Unit,
  onImportPortfolioJson: (Uri) -> Unit,
  onOpenTransferDestination: (TransferDestination) -> Unit = {},
  onDismissTransfer: () -> Unit = {},
  onDismissTransferId: (String) -> Unit = { onDismissTransfer() },
  onStopTask: (ActiveTransferStatus) -> Unit = {},
  onShowFloatingBubble: () -> Unit = {},
  onOpenWebDeploy: (initialHtmlMode: Boolean) -> Unit = {},
  onOpenRepoApkBuilder: (owner: String, repo: String) -> Unit = { _, _ -> },
  onOpenLinkDialog: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val isTokenAuth = state.session.authMode == AuthMode.TOKEN
  val requestNotifThen = rememberNotificationPermissionRunner()
  var pendingImportZipUri by remember { mutableStateOf<Uri?>(null) }
  var selectedExportRepo by remember { mutableStateOf<CachedRepoEntity?>(state.repos.firstOrNull()) }
  var showRepoDropdown by remember { mutableStateOf(false) }
  var selectedApkRepo by remember(state.repos) { mutableStateOf<CachedRepoEntity?>(state.repos.firstOrNull()) }
  var showApkRepoDropdown by remember { mutableStateOf(false) }
  var isPullRefreshing by remember { mutableStateOf(false) }

  LaunchedEffect(isPullRefreshing, state.isSyncing, state.isLoading) {
    if (isPullRefreshing && !state.isSyncing && !state.isLoading) {
      delay(250)
      isPullRefreshing = false
    }
  }

  val importZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      pendingImportZipUri = uri
    }
  }

  val exportZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    val target = selectedExportRepo
    if (uri != null && target != null) {
      onExportRepoZip(target.ownerLogin, target.name, target.defaultBranch, uri)
    }
  }

  val exportJsonLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) onExportPortfolioJson(uri)
  }

  val importJsonLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) onImportPortfolioJson(uri)
  }

  PullToRefreshBox(
    isRefreshing = isPullRefreshing,
    onRefresh = {
      isPullRefreshing = true
      onSyncNow()
    },
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding(),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
    item(key = "transfer_header") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Import, Export & Deploy", style = MaterialTheme.typography.headlineSmall)
            Text(
              text = "Transfer ZIPs, deploy websites & track live GitHub sync",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          SyncPulsePill(
            isSyncing = state.isSyncing,
            isRealtimeEnabled = state.session.syncIntervalSeconds > 0,
            lastSyncMs = state.session.lastSyncTimestampMs,
            isOnline = state.isOnline,
          )
        }
        OutlinedButton(
          onClick = onOpenLinkDialog,
          shape = RoundedCornerShape(50),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("transfer_open_link_button"),
        ) {
          Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Open Any Repository by Link")
        }
      }
    }

    if (state.activeTransfers.isNotEmpty()) {
      items(items = state.activeTransfers, key = { "active_transfer_${it.id}" }) { transfer ->
        TransferProgressBanner(
          status = transfer,
          onOpenTarget = onOpenTransferDestination,
          onDismiss = { onDismissTransferId(transfer.id) },
          onStop = if (transfer.isRunning && transfer.actionKind == TransferActionKind.MONITOR_APK_BUILD) {
            { onStopTask(transfer) }
          } else {
            null
          },
        )
      }
      if (state.isTransferBubbleHidden) {
        item(key = "show_bubble_cta") {
          FilledTonalButton(
            onClick = onShowFloatingBubble,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Show Floating Progress Bubble (${state.activeTransfers.size} Active)")
          }
        }
      }
    }

    if (state.isLoading || state.isSyncing) {
      item(key = "progress") {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      }
    }

    item(key = "web_deploy_hub_card") {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), MaterialTheme.shapes.large),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Public,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text("Website & HTML Deploy (GitHub Pages)", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Publish a full static website or single HTML file and get a live .github.io URL",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Button(
              onClick = { onOpenWebDeploy(false) },
              enabled = isTokenAuth,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .weight(1f)
                .testTag("hub_deploy_website_button"),
            ) {
              Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Full Website", maxLines = 1)
            }
            OutlinedButton(
              onClick = { onOpenWebDeploy(true) },
              enabled = isTokenAuth,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .weight(1f)
                .testTag("hub_deploy_html_button"),
            ) {
              Icon(Icons.Rounded.Html, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Deploy HTML", maxLines = 1)
            }
          }
        }
      }
    }

    item(key = "apk_builder_hub_card") {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f), MaterialTheme.shapes.large),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Android,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondary,
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text("Build, Download & Install APK", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Compile Android APK on GitHub Actions, download .apk & install directly",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (state.repos.isNotEmpty()) {
            Box {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                onClick = { showApkRepoDropdown = true },
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                  Text(
                    text = selectedApkRepo?.fullName ?: "Select Android repository",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Pick repository")
                }
              }
              DropdownMenu(
                expanded = showApkRepoDropdown,
                onDismissRequest = { showApkRepoDropdown = false },
              ) {
                state.repos.forEach { repo ->
                  DropdownMenuItem(
                    text = { Text(repo.fullName, fontFamily = JetBrainsMonoFamily) },
                    onClick = {
                      selectedApkRepo = repo
                      showApkRepoDropdown = false
                    },
                  )
                }
              }
            }

            Button(
              onClick = {
                selectedApkRepo?.let { repo ->
                  onOpenRepoApkBuilder(repo.ownerLogin, repo.name)
                }
              },
              enabled = selectedApkRepo != null,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("hub_open_apk_builder_button"),
            ) {
              Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Open APK Build & Install Studio")
            }
          } else {
            Text(
              text = "Sync or create an Android repository first to build APKs.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item(key = "import_zip_card") {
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
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.FileUpload,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text("Import Project ZIP to GitHub", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Pick any local .zip archive to create & push a live GitHub repo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Button(
            onClick = {
              requestNotifThen {
                importZipLauncher.launch(
                  arrayOf(
                    "application/zip",
                    "application/x-zip-compressed",
                    "multipart/x-zip",
                    "application/octet-stream",
                  )
                )
              }
            },
            enabled = isTokenAuth && !state.isLoading,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("import_zip_new_repo_button"),
          ) {
            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isTokenAuth) "Select .zip & Import" else "Sign in with Token to Import")
          }
        }
      }
    }

    item(key = "export_zip_card") {
      val currentTarget = selectedExportRepo ?: state.repos.firstOrNull()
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
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Archive,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text("Export Repository Archive (.zip)", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Save a full branch snapshot directly to your device storage",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Box {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(enabled = state.repos.isNotEmpty()) { showRepoDropdown = true }
                .padding(14.dp),
            ) {
              Text(
                text = currentTarget?.fullName ?: "No repositories synced yet",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            DropdownMenu(
              expanded = showRepoDropdown,
              onDismissRequest = { showRepoDropdown = false },
            ) {
              state.repos.forEach { repo ->
                DropdownMenuItem(
                  text = { Text(repo.fullName, fontFamily = JetBrainsMonoFamily) },
                  onClick = {
                    selectedExportRepo = repo
                    showRepoDropdown = false
                  },
                )
              }
            }
          }

          OutlinedButton(
            onClick = {
              val target = currentTarget ?: return@OutlinedButton
              selectedExportRepo = target
              requestNotifThen {
                exportZipLauncher.launch("${target.name}_${target.defaultBranch}.zip")
              }
            },
            enabled = currentTarget != null && !state.isLoading,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("export_selected_repo_zip_button"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export Selected Repository")
          }
        }
      }
    }

    item(key = "portfolio_backup_card") {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Text("Portfolio Manifest (.json)", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Export your repository catalog & pinned widget shortcuts, or restore from a backup file.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                requestNotifThen {
                  exportJsonLauncher.launch("repopulse_portfolio.json")
                }
              },
              enabled = state.repos.isNotEmpty(),
              modifier = Modifier
                .weight(1f)
                .testTag("export_json_button"),
            ) {
              Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Export JSON")
            }
            OutlinedButton(
              onClick = {
                requestNotifThen {
                  importJsonLauncher.launch(
                    arrayOf("application/json", "text/plain", "application/octet-stream")
                  )
                }
              },
              modifier = Modifier
                .weight(1f)
                .testTag("import_json_button"),
            ) {
              Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Import JSON")
            }
          }
        }
      }
    }

    item(key = "sync_feed_header") {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Text("Real-Time Sync Log", style = MaterialTheme.typography.titleMedium)
          if (state.session.rateLimitRemaining >= 0) {
            Text(
              text = "GitHub API Quota: ${state.session.rateLimitRemaining}/${state.session.rateLimitTotal} remaining",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        TextButton(onClick = onSyncNow) {
          Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Sync Now")
        }
      }
    }

    if (state.syncActivities.isEmpty()) {
      item(key = "empty_feed") {
        Text(
          text = "No sync events recorded yet.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(items = state.syncActivities, key = { it.id }) { event ->
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(
                  when (event.category) {
                    "ERROR", "DELETE" -> MaterialTheme.colorScheme.error
                    "SYNC" -> SyncActiveColor
                    else -> MaterialTheme.colorScheme.primary
                  }
                ),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = event.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = event.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = formatShortTime(event.timestampMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
  }

  pendingImportZipUri?.let { zipUri ->
    var repoName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("Imported via GitHub Pro") }
    var isPrivate by remember { mutableStateOf(false) }
    var commitMessage by remember { mutableStateOf("Initial ZIP import via GitHub Pro") }

    AlertDialog(
      onDismissRequest = { pendingImportZipUri = null },
      title = { Text("Create & Import from ZIP", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = repoName,
            onValueChange = { repoName = it.replace(" ", "-") },
            label = { Text("New Repository Name") },
            placeholder = { Text("imported-project") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = commitMessage,
            onValueChange = { commitMessage = it },
            label = { Text("Commit message") },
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
      },
      confirmButton = {
        Button(
          onClick = {
            pendingImportZipUri = null
            requestNotifThen {
              onImportZipAsNewRepo(zipUri, repoName, description, isPrivate, commitMessage)
            }
          },
          enabled = repoName.trim().isNotEmpty(),
        ) {
          Text("Import & Push")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingImportZipUri = null }) { Text("Cancel") }
      },
    )
  }
}
