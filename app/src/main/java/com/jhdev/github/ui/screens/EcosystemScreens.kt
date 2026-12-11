package com.jhdev.github.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.remote.GistDto
import com.jhdev.github.data.remote.NotificationDto
import com.jhdev.github.ui.components.ExpandableTextBlock
import com.jhdev.github.ui.components.IosPillSearchBar
import com.jhdev.github.ui.components.LanguageDotLabel
import com.jhdev.github.ui.components.bounceClick
import com.jhdev.github.ui.components.formatIsoDateShort
import com.jhdev.github.ui.components.rememberNotificationPermissionRunner
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.StarGoldColor
import com.jhdev.github.util.ErrorDiagnosticEntry
import com.jhdev.github.util.ErrorDiagnosticsBus
import com.jhdev.github.util.GitHubScopeCatalog
import com.jhdev.github.util.GitHubUrlParser
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsInboxDialog(
  notifications: List<NotificationDto>,
  isTokenAuth: Boolean,
  isLoading: Boolean,
  oauthScopes: String = "",
  onRefresh: () -> Unit,
  onMarkRead: (String) -> Unit,
  onMarkAllRead: () -> Unit,
  onOpenRepo: (owner: String, repo: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  var isPullRefreshing by remember { mutableStateOf(false) }
  LaunchedEffect(isPullRefreshing, isLoading) {
    if (isPullRefreshing && !isLoading) {
      delay(250)
      isPullRefreshing = false
    }
  }
  val hasNotificationsScope = remember(isTokenAuth, oauthScopes) {
    if (!isTokenAuth) false
    else if (oauthScopes.isBlank()) true // fine-grained or unparsed header
    else GitHubScopeCatalog.isScopeGranted(
      GitHubScopeCatalog.parseGrantedScopes(oauthScopes),
      "notifications",
    )
  }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
      topBar = {
        TopAppBar(
          navigationIcon = {
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_notifications_button")) {
              Icon(Icons.Rounded.Close, contentDescription = "Close notifications")
            }
          },
          title = {
            Column {
              Text("Inbox & Alerts", style = MaterialTheme.typography.titleMedium)
              val unreadCount = notifications.count { it.unread }
              Text(
                text = if (isTokenAuth) "$unreadCount unread" else "Token sign-in required for private alerts",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          },
          actions = {
            if (isTokenAuth && notifications.any { it.unread }) {
              IconButton(onClick = onMarkAllRead, modifier = Modifier.testTag("mark_all_notifications_read")) {
                Icon(Icons.Rounded.DoneAll, contentDescription = "Mark all read")
              }
            }
            IconButton(onClick = onRefresh) {
              Icon(Icons.Rounded.Refresh, contentDescription = "Refresh notifications")
            }
          },
        )
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (isLoading) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (isTokenAuth && !hasNotificationsScope) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Text(
                text = "Your token lacks the 'notifications' scope. Generate a full-access token to read private alerts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = {
                  runCatching {
                    context.startActivity(
                      Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL),
                      ),
                    )
                  }
                },
                modifier = Modifier.testTag("fix_notifications_scope_button"),
              ) {
                Text("Add Scope", maxLines = 1)
              }
            }
          }
        }
        PullToRefreshBox(
          isRefreshing = isPullRefreshing,
          onRefresh = {
            isPullRefreshing = true
            onRefresh()
          },
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        ) {
        if (notifications.isEmpty()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(32.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.NotificationsNone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(14.dp))
              Text("All Caught Up", style = MaterialTheme.typography.titleMedium)
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = if (isTokenAuth) {
                  "No unread mentions, PR reviews, or repository alerts."
                } else {
                  "Connect with a GitHub Token (notifications scope) to read your live GitHub inbox."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(notifications, key = { it.id }) { notif ->
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (notif.unread) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(
                    width = 1.dp,
                    color = if (notif.unread) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(20.dp),
                  )
                  .bounceClick {
                    if (notif.unread) onMarkRead(notif.id)
                    val parts = notif.repository.fullName.split("/")
                    if (parts.size == 2) {
                      onDismiss()
                      onOpenRepo(parts[0], parts[1])
                    }
                  },
              ) {
                Row(
                  verticalAlignment = Alignment.Top,
                  modifier = Modifier.padding(14.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .padding(top = 6.dp)
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(if (notif.unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = notif.repository.fullName,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                      ) {
                        Text(
                          text = notif.subject.type,
                          style = MaterialTheme.typography.labelSmall,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                      }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    ExpandableTextBlock(
                      text = notif.subject.title,
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      collapsedLines = 2,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = "${notif.reason} • ${formatIsoDateShort(notif.updatedAt)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GistsStudioDialog(
  gists: List<GistDto>,
  canWrite: Boolean,
  isLoading: Boolean,
  statusMessage: String? = null,
  errorMessage: String? = null,
  onClearMessages: () -> Unit = {},
  onRefresh: () -> Unit,
  onOpenGistDetail: (gistId: String, onLoaded: (GistDto) -> Unit) -> Unit,
  onCreateGist: (description: String, files: Map<String, String>, isPublic: Boolean) -> Unit,
  onUpdateGist: (gistId: String, description: String, originalFiles: Set<String>, updatedFiles: Map<String, String>) -> Unit,
  onDeleteGist: (gistId: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val clipboardManager = LocalClipboardManager.current
  LaunchedEffect(errorMessage) {
    if (!errorMessage.isNullOrBlank()) {
      ErrorDiagnosticsBus.record(
        source = "Gists & Snippets",
        summary = errorMessage,
        details = errorMessage,
      )
    }
  }
  var editingGist by remember { mutableStateOf<GistDto?>(null) }
  var creatingNewGist by remember { mutableStateOf(false) }
  var gistToDelete by remember { mutableStateOf<GistDto?>(null) }
  var visibilityFilter by remember { mutableStateOf("all") }
  var searchQuery by remember { mutableStateOf("") }
  var isPullRefreshing by remember { mutableStateOf(false) }

  LaunchedEffect(isPullRefreshing, isLoading) {
    if (isPullRefreshing && !isLoading) {
      delay(250)
      isPullRefreshing = false
    }
  }

  val filteredGists = remember(gists, visibilityFilter, searchQuery) {
    val q = searchQuery.trim().lowercase()
    gists.filter { gist ->
      val matchesVis = when (visibilityFilter) {
        "public" -> gist.isPublic
        "secret" -> !gist.isPublic
        else -> true
      }
      val matchesQuery = q.isEmpty() ||
        gist.description.orEmpty().lowercase().contains(q) ||
        gist.files.keys.any { it.lowercase().contains(q) }
      matchesVis && matchesQuery
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
      topBar = {
        TopAppBar(
          navigationIcon = {
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_gists_button")) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Gists Studio")
            }
          },
          title = {
            Column {
              Text("Gists & Snippets", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "${filteredGists.size} snippets",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          },
          actions = {
            IconButton(onClick = onRefresh) {
              Icon(Icons.Rounded.Refresh, contentDescription = "Refresh gists")
            }
          },
        )
      },
      floatingActionButton = {
        if (canWrite) {
          FloatingActionButton(
            onClick = { creatingNewGist = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("new_gist_fab"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create Gist")
          }
        }
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (isLoading) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        val bannerText = errorMessage ?: statusMessage
        if (!bannerText.isNullOrBlank()) {
          val isError = errorMessage != null
          val isScopeIssue = isError && (
            bannerText.contains("404") ||
              bannerText.contains("403") ||
              bannerText.contains("scope", ignoreCase = true) ||
              bannerText.contains("gist", ignoreCase = true)
            )
          val context = androidx.compose.ui.platform.LocalContext.current
          var copiedGistErr by remember(bannerText) { mutableStateOf(false) }
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                SelectionContainer(modifier = Modifier.weight(1f)) {
                  Text(
                    text = bannerText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
                if (isError) {
                  TextButton(
                    onClick = {
                      val report = ErrorDiagnosticsBus.formatReport(
                        ErrorDiagnosticEntry(
                          source = "Gists & Snippets",
                          summary = bannerText,
                          details = bannerText,
                        ),
                      )
                      clipboardManager.setText(AnnotatedString(report))
                      copiedGistErr = true
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("copy_gist_error_button"),
                  ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (copiedGistErr) "Copied" else "Copy", style = MaterialTheme.typography.labelSmall)
                  }
                }
                IconButton(onClick = onClearMessages, modifier = Modifier.size(26.dp)) {
                  Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(15.dp))
                }
              }
              if (isScopeIssue) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                  onClick = {
                    val url = GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                  },
                  contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                ) {
                  Text("Fix Token Scopes on GitHub (Add 'gist')", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }
        }

        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
          IosPillSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search gists by filename or description...",
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All", "public" to "Public", "secret" to "Secret").forEach { (key, label) ->
              androidx.compose.material3.FilterChip(
                selected = visibilityFilter == key,
                onClick = { visibilityFilter = key },
                shape = RoundedCornerShape(50),
                label = { Text(label) },
              )
            }
          }
        }

        PullToRefreshBox(
          isRefreshing = isPullRefreshing,
          onRefresh = {
            isPullRefreshing = true
            onRefresh()
          },
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        ) {
        if (filteredGists.isEmpty()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(32.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text("No Gists Found", style = MaterialTheme.typography.titleMedium)
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = if (canWrite) "Tap + to save a quick code snippet or multi-file config."
                else "No matching public gists available.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(filteredGists, key = { it.id }) { gist ->
              val primaryFile = gist.files.entries.firstOrNull()
              val fileName = primaryFile?.key ?: "snippet.txt"
              val lang = primaryFile?.value?.language.orEmpty()
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                  .bounceClick {
                    onOpenGistDetail(gist.id) { fullGist ->
                      editingGist = fullGist
                    }
                  },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(14.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = if (gist.isPublic) Icons.Rounded.Public else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = fileName,
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      fontFamily = JetBrainsMonoFamily,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (!gist.description.isNullOrBlank()) {
                      ExpandableTextBlock(
                        text = gist.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        collapsedLines = 2,
                      )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                      if (lang.isNotBlank()) LanguageDotLabel(language = lang)
                      Text(
                        text = "${gist.files.size} file(s) • ${formatIsoDateShort(gist.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  IconButton(
                    onClick = {
                      onOpenGistDetail(gist.id) { fullGist ->
                        val textToCopy = fullGist.files.entries.firstOrNull()?.value?.content.orEmpty()
                        if (textToCopy.isNotEmpty()) {
                          clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(textToCopy))
                        }
                      }
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ContentPaste,
                      contentDescription = "Copy gist code",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                  if (canWrite) {
                    IconButton(onClick = { gistToDelete = gist }) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete gist",
                        tint = MaterialTheme.colorScheme.error,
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

  gistToDelete?.let { target ->
    val primary = target.files.keys.firstOrNull() ?: target.id
    AlertDialog(
      onDismissRequest = { gistToDelete = null },
      title = { Text("Delete Gist?") },
      text = { Text("Permanently delete snippet '$primary' from GitHub?") },
      confirmButton = {
        Button(
          onClick = {
            gistToDelete = null
            onDeleteGist(target.id)
          },
          colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { gistToDelete = null }) { Text("Cancel") }
      },
    )
  }

  if (creatingNewGist || editingGist != null) {
    MultiFileGistEditorDialog(
      existing = editingGist,
      canWrite = canWrite,
      onDismiss = {
        creatingNewGist = false
        editingGist = null
      },
      onCopyActive = { code ->
        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(code))
      },
      onSave = { desc, isPublic, originalKeys, filesMap ->
        val existingGist = editingGist
        if (existingGist == null) {
          onCreateGist(desc, filesMap, isPublic)
        } else {
          onUpdateGist(existingGist.id, desc, originalKeys, filesMap)
        }
        creatingNewGist = false
        editingGist = null
      },
    )
  }
}

@Composable
private fun MultiFileGistEditorDialog(
  existing: GistDto?,
  canWrite: Boolean,
  onDismiss: () -> Unit,
  onCopyActive: (String) -> Unit,
  onSave: (
    description: String,
    isPublic: Boolean,
    originalKeys: Set<String>,
    filesMap: Map<String, String>,
  ) -> Unit,
) {
  val initialFiles = remember(existing) {
    if (existing == null || existing.files.isEmpty()) {
      listOf("snippet.kt" to "")
    } else {
      existing.files.entries.map { it.key to it.value.content.orEmpty() }
    }
  }
  val originalKeys = remember(existing) { existing?.files?.keys?.toSet().orEmpty() }

  var fileEntries by remember(existing) { mutableStateOf(initialFiles) }
  var selectedIndex by remember(existing) { androidx.compose.runtime.mutableIntStateOf(0) }
  var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
  var isPublic by remember(existing) { mutableStateOf(existing?.isPublic ?: true) }

  val safeIndex = selectedIndex.coerceIn(0, (fileEntries.size - 1).coerceAtLeast(0))
  val activeEntry = fileEntries.getOrNull(safeIndex) ?: ("snippet.kt" to "")

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(if (existing == null) "New GitHub Gist" else "Edit Gist (${fileEntries.size} files)")
        IconButton(
          onClick = { onCopyActive(activeEntry.second) },
          modifier = Modifier.size(32.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentPaste,
            contentDescription = "Copy file code",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
      ) {
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Description") },
          singleLine = true,
          readOnly = !canWrite,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
        ) {
          fileEntries.forEachIndexed { idx, (name, _) ->
            androidx.compose.material3.FilterChip(
              selected = idx == safeIndex,
              onClick = { selectedIndex = idx },
              label = {
                Text(
                  text = name.ifBlank { "file-${idx + 1}" },
                  fontFamily = JetBrainsMonoFamily,
                  maxLines = 1,
                )
              },
              trailingIcon = if (canWrite && fileEntries.size > 1) {
                {
                  IconButton(
                    onClick = {
                      val updated = fileEntries.toMutableList().apply { removeAt(idx) }
                      fileEntries = updated
                      selectedIndex = idx.coerceAtMost(updated.lastIndex)
                    },
                    modifier = Modifier.size(18.dp),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove file", modifier = Modifier.size(13.dp))
                  }
                }
              } else null,
            )
          }
          if (canWrite) {
            FilledTonalButton(
              onClick = {
                val nextNum = fileEntries.size + 1
                fileEntries = fileEntries + ("file$nextNum.txt" to "")
                selectedIndex = fileEntries.lastIndex
              },
              shape = RoundedCornerShape(50),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
              modifier = Modifier.height(32.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("Add File", style = MaterialTheme.typography.labelSmall)
            }
          }
        }

        OutlinedTextField(
          value = activeEntry.first,
          onValueChange = { newName ->
            fileEntries = fileEntries.mapIndexed { idx, pair ->
              if (idx == safeIndex) newName to pair.second else pair
            }
          },
          label = { Text("Filename") },
          singleLine = true,
          readOnly = !canWrite,
          modifier = Modifier.fillMaxWidth(),
        )

        if (!canWrite) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            SelectionContainer {
              Text(
                text = activeEntry.second,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        } else {
          OutlinedTextField(
            value = activeEntry.second,
            onValueChange = { newCode ->
              fileEntries = fileEntries.mapIndexed { idx, pair ->
                if (idx == safeIndex) pair.first to newCode else pair
              }
            },
            label = { Text("Snippet Code") },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
            minLines = 6,
            maxLines = 10,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        if (existing == null && canWrite) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Public Gist", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isPublic, onCheckedChange = { isPublic = it })
          }
        }
      }
    },
    confirmButton = {
      if (canWrite) {
        val validMap = LinkedHashMap<String, String>().apply {
          fileEntries.forEach { (k, v) ->
            val cleanKey = k.trim()
            if (cleanKey.isNotEmpty() && v.isNotBlank()) {
              put(cleanKey, v)
            }
          }
        }
        Button(
          onClick = { onSave(description, isPublic, originalKeys, validMap) },
          enabled = validMap.isNotEmpty(),
        ) {
          Text(if (existing == null) "Create" else "Save")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchDialog(
  results: List<CachedRepoEntity>,
  isSearching: Boolean,
  canFork: Boolean,
  onSearch: (String) -> Unit,
  onOpenRepo: (owner: String, repo: String) -> Unit,
  onForkRepo: (owner: String, repo: String) -> Unit,
  onDownloadRepoZip: (owner: String, repo: String, branch: String, uri: Uri) -> Unit = { _, _, _, _ -> },
  onDismiss: () -> Unit,
) {
  val clipboardManager = LocalClipboardManager.current
  val requestNotifThen = rememberNotificationPermissionRunner()
  var query by remember { mutableStateOf("") }
  val parsedUrl = remember(query) { GitHubUrlParser.extractFirstUrlOrRepoFromText(query) }
  var pendingDownloadTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }

  val exportZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    val target = pendingDownloadTarget
    pendingDownloadTarget = null
    if (uri != null && target != null) {
      onDownloadRepoZip(target.first, target.second, target.third, uri)
    }
  }

  fun triggerDownload(owner: String, repo: String, branch: String) {
    val safeBranch = branch.ifBlank { "HEAD" }
    pendingDownloadTarget = Triple(owner, repo, safeBranch)
    requestNotifThen {
      exportZipLauncher.launch("${repo}_${safeBranch}.zip")
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
      topBar = {
        TopAppBar(
          navigationIcon = {
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_global_search_button")) {
              Icon(Icons.Rounded.Close, contentDescription = "Close global search")
            }
          },
          title = {
            Column {
              Text("Search & GitHub URLs", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Search worldwide or paste any GitHub URL to view, download, or fork",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
        )
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp),
      ) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          IosPillSearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search or paste https://github.com/...",
            onSubmit = { if (query.isNotBlank()) onSearch(query) },
            trailingSlot = {
              IconButton(
                onClick = {
                  val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                  if (clip.isNotEmpty()) {
                    val extracted = GitHubUrlParser.extractFirstUrlOrRepoFromText(clip)
                    query = extracted?.fullName ?: clip
                    onSearch(query)
                  }
                },
                modifier = Modifier
                  .size(34.dp)
                  .testTag("paste_github_url_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentPaste,
                  contentDescription = "Paste GitHub URL",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            },
            modifier = Modifier
              .weight(1f)
              .testTag("global_search_input"),
          )
          Button(
            onClick = { if (query.isNotBlank()) onSearch(query) },
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .height(50.dp)
              .testTag("global_search_submit"),
          ) {
            Icon(Icons.Rounded.Search, contentDescription = "Search")
          }
        }

        AnimatedVisibility(visible = parsedUrl != null) {
          parsedUrl?.let { target ->
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .testTag("global_url_direct_card"),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Direct Repo: ${target.fullName}" +
                      (target.branch?.let { " ($it)" } ?: ""),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  FilledTonalButton(
                    onClick = {
                      onDismiss()
                      onOpenRepo(target.owner, target.repo)
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("global_url_view_button"),
                  ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("View", style = MaterialTheme.typography.labelMedium)
                  }
                  OutlinedButton(
                    onClick = { triggerDownload(target.owner, target.repo, target.branch ?: "HEAD") },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("global_url_download_button"),
                  ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ZIP", style = MaterialTheme.typography.labelMedium)
                  }
                  if (canFork) {
                    Button(
                      onClick = {
                        onDismiss()
                        onForkRepo(target.owner, target.repo)
                      },
                      shape = RoundedCornerShape(50),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("global_url_fork_button"),
                    ) {
                      Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(15.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Fork", style = MaterialTheme.typography.labelMedium)
                    }
                  }
                }
              }
            }
          }
        }

        if (isSearching) {
          Spacer(modifier = Modifier.height(10.dp))
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (results.isEmpty() && !isSearching) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                imageVector = Icons.Rounded.Explore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text("Search or Open Any GitHub URL", style = MaterialTheme.typography.titleMedium)
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Search keywords, paste https://github.com/owner/repo, download ZIP, or fork to your account.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(results, key = { it.id }) { repo ->
              Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                  .bounceClick {
                    onDismiss()
                    onOpenRepo(repo.ownerLogin, repo.name)
                  }
                  .testTag("global_result_${repo.name}"),
              ) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.padding(14.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    if (repo.ownerAvatarUrl.isNotBlank()) {
                      AsyncImage(
                        model = repo.ownerAvatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                          .size(34.dp)
                          .clip(CircleShape),
                      )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = repo.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (repo.language.isNotBlank()) LanguageDotLabel(language = repo.language)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Icon(Icons.Rounded.Star, contentDescription = null, tint = StarGoldColor, modifier = Modifier.size(14.dp))
                          Spacer(modifier = Modifier.width(3.dp))
                          Text(text = repo.starsCount.toString(), style = MaterialTheme.typography.labelSmall)
                        }
                      }
                    }
                  }
                  if (repo.description.isNotBlank()) {
                    ExpandableTextBlock(
                      text = repo.description,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      collapsedLines = 2,
                    )
                  }
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    FilledTonalButton(
                      onClick = {
                        onDismiss()
                        onOpenRepo(repo.ownerLogin, repo.name)
                      },
                      shape = RoundedCornerShape(50),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("View", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                      onClick = { triggerDownload(repo.ownerLogin, repo.name, repo.defaultBranch) },
                      shape = RoundedCornerShape(50),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("ZIP", style = MaterialTheme.typography.labelSmall)
                    }
                    if (canFork) {
                      OutlinedButton(
                        onClick = {
                          onDismiss()
                          onForkRepo(repo.ownerLogin, repo.name)
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f),
                      ) {
                        Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Fork", style = MaterialTheme.typography.labelSmall)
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
}
