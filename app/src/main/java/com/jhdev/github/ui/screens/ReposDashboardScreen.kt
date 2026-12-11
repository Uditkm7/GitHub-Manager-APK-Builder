package com.jhdev.github.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jhdev.github.R
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.local.SavedAccount
import com.jhdev.github.data.remote.GistDto
import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.sync.TransferActionKind
import com.jhdev.github.ui.components.AccountSwitcherSheet
import com.jhdev.github.ui.components.BentoHeroCard
import com.jhdev.github.ui.components.ChangeTokenDialog
import com.jhdev.github.ui.components.ConfirmDeleteRepoDialog
import com.jhdev.github.ui.components.CreateRepoDialog
import com.jhdev.github.ui.components.ExpandableTextBlock
import com.jhdev.github.ui.components.IosPillSearchBar
import com.jhdev.github.ui.components.LanguageDotLabel
import com.jhdev.github.ui.components.SetupGuideModal
import com.jhdev.github.ui.components.SkyHighlightFeaturedCard
import com.jhdev.github.ui.components.SyncPulsePill
import com.jhdev.github.ui.components.VisibilityBadge
import com.jhdev.github.ui.components.bounceClick
import com.jhdev.github.ui.components.formatIsoDateShort
import com.jhdev.github.ui.components.rememberNotificationPermissionRunner
import com.jhdev.github.ui.state.MainUiState
import com.jhdev.github.ui.state.ReadyApkItem
import com.jhdev.github.ui.state.RepoFilter
import com.jhdev.github.ui.state.RepoSort
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.StarGoldColor
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.ThemePreference
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.GitHubUrlParser
import com.jhdev.github.util.ParsedGitHubRepo
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReposDashboardScreen(
  state: MainUiState,
  isDarkThemeActive: Boolean,
  onSearchChange: (String) -> Unit,
  onFilterSelect: (RepoFilter) -> Unit,
  onSortSelect: (RepoSort) -> Unit,
  onSyncNow: () -> Unit,
  onToggleThemeQuick: (ThemePreference) -> Unit,
  onOpenRepo: (owner: String, repo: String) -> Unit,
  onOpenRepoWithTarget: (ParsedGitHubRepo) -> Unit = { onOpenRepo(it.owner, it.repo) },
  onOpenLinkDialog: () -> Unit = {},
  onToggleStar: (String) -> Unit,
  onTogglePinWidget: (String) -> Unit,
  onCreateRepo: (name: String, desc: String, isPrivate: Boolean, autoInit: Boolean, gitignore: String?, license: String?) -> Unit,
  onDeleteRepo: (owner: String, repo: String) -> Unit,
  onSwitchAccount: (String) -> Unit,
  onRemoveAccount: (String) -> Unit,
  onAddAccount: () -> Unit,
  onRefreshEcosystem: () -> Unit,
  onMarkNotificationRead: (String) -> Unit,
  onMarkAllNotificationsRead: () -> Unit,
  onLoadGistDetail: (String, (GistDto) -> Unit) -> Unit,
  onCreateGist: (String, Map<String, String>, Boolean) -> Unit,
  onUpdateGist: (String, String, Set<String>, Map<String, String>) -> Unit,
  onDeleteGist: (String) -> Unit,
  onClearGistMessages: () -> Unit = {},
  onSearchGlobal: (String) -> Unit,
  onForkGlobalRepo: (String, String) -> Unit,
  onDownloadRepoZip: (owner: String, repo: String, branch: String, uri: Uri) -> Unit = { _, _, _, _ -> },
  onOpenWebDeploy: (initialHtmlMode: Boolean) -> Unit = {},
  onUpdateAccountToken: (accountKey: String?, newToken: String, onDone: (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> },
  onInstallReadyApk: (File) -> Unit = {},
  onDismissReadyApk: (ReadyApkItem) -> Unit = {},
  onOpenRepoApkBuilder: (owner: String, repo: String) -> Unit = { _, _ -> },
  onBuildAndInstallRepo: (owner: String, repo: String, branch: String) -> Unit = { _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  val requestNotifThen = rememberNotificationPermissionRunner()
  var showCreateDialog by remember { mutableStateOf(false) }
  var repoToDelete by remember { mutableStateOf<CachedRepoEntity?>(null) }
  var showSortMenu by remember { mutableStateOf(false) }
  var showAccountSheet by remember { mutableStateOf(false) }
  var showSetupGuide by remember { mutableStateOf(false) }
  var showNotificationsDialog by remember { mutableStateOf(false) }
  var showGistsDialog by remember { mutableStateOf(false) }
  var showGlobalSearchDialog by remember { mutableStateOf(false) }
  var pendingUrlDownload by remember { mutableStateOf<Triple<String, String, String>?>(null) }
  var tokenTargetAccount by remember { mutableStateOf<SavedAccount?>(null) }
  var isUpdatingToken by remember { mutableStateOf(false) }
  var updateTokenError by remember { mutableStateOf<String?>(null) }
  var isPullRefreshing by remember { mutableStateOf(false) }

  LaunchedEffect(isPullRefreshing, state.isSyncing, state.ecosystem.isLoadingEcosystem) {
    if (isPullRefreshing && !state.isSyncing && !state.ecosystem.isLoadingEcosystem) {
      delay(250)
      isPullRefreshing = false
    }
  }

  val urlZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    val target = pendingUrlDownload
    pendingUrlDownload = null
    if (uri != null && target != null) {
      onDownloadRepoZip(target.first, target.second, target.third, uri)
    }
  }

  val parsedSearchUrl = remember(state.searchQuery) { GitHubUrlParser.extractFirstUrlOrRepoFromText(state.searchQuery) }

  val isTokenAuth = state.session.authMode == AuthMode.TOKEN
  val totalStars = remember(state.repos) { state.repos.sumOf { it.starsCount } }
  val publicCount = remember(state.repos) { state.repos.count { !it.isPrivate } }
  val privateCount = remember(state.repos) { state.repos.count { it.isPrivate } }
  val offlineCount = state.offlineRepoKeys.size
  val firstName = remember(state.session.userName, state.session.userLogin) {
    state.session.userName.trim().substringBefore(" ").ifBlank { state.session.userLogin }
  }
  val featuredRepo = remember(state.filteredRepos, state.session.pinnedRepos) {
    state.filteredRepos.firstOrNull { it.fullName in state.session.pinnedRepos }
      ?: state.filteredRepos.firstOrNull()
  }
  val remainingRepos = remember(state.filteredRepos, featuredRepo) {
    if (featuredRepo == null) emptyList() else state.filteredRepos.filterNot { it.id == featuredRepo.id }
  }
  val activeApkBuilds = remember(state.activeTransfers) {
    state.activeTransfers.filter {
      it.isRunning && (
        it.actionKind == TransferActionKind.MONITOR_APK_BUILD ||
          it.actionKind == TransferActionKind.DOWNLOAD_ARTIFACT_APK ||
          it.actionKind == TransferActionKind.DOWNLOAD_RELEASE_APK
        )
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.statusBars,
    floatingActionButton = {
      if (isTokenAuth) {
        ExtendedFloatingActionButton(
          onClick = { showCreateDialog = true },
          shape = RoundedCornerShape(50),
          icon = { Icon(Icons.Rounded.Add, contentDescription = "Create repository") },
          text = { Text("New Repo") },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("new_repo_fab"),
        )
      }
    },
  ) { innerPadding ->
    PullToRefreshBox(
      isRefreshing = isPullRefreshing,
      onRefresh = {
        isPullRefreshing = true
        onSyncNow()
        onRefreshEcosystem()
      },
      modifier = Modifier
        .fillMaxSize()
        .padding(top = innerPadding.calculateTopPadding()),
    ) {
      LazyColumn(
        contentPadding = PaddingValues(
          top = 10.dp,
          bottom = innerPadding.calculateBottomPadding() + 92.dp,
          start = 16.dp,
          end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
      item(key = "ios_greeting_header") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .bounceClick { showAccountSheet = true }
                .padding(vertical = 2.dp)
                .testTag("account_switcher_trigger"),
            ) {
              if (state.session.userAvatarUrl.isNotBlank()) {
                AsyncImage(
                  model = state.session.userAvatarUrl,
                  contentDescription = "User avatar",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
                )
              } else {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = state.session.userLogin.take(1).uppercase(),
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                  text = "Hello, $firstName 👋",
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = "@${state.session.userLogin}" +
                      if (state.session.savedAccounts.size > 1) " • ${state.session.savedAccounts.size} accts" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                  )
                  Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Switch GitHub account",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              // Adaptive high-contrast circular Bell button with live unread dot
              Box {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.inverseSurface,
                  modifier = Modifier
                    .size(44.dp)
                    .bounceClick {
                      onRefreshEcosystem()
                      showNotificationsDialog = true
                    }
                    .testTag("notifications_bell_button"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.Notifications,
                      contentDescription = "GitHub notifications",
                      tint = MaterialTheme.colorScheme.inverseOnSurface,
                      modifier = Modifier.size(21.dp),
                    )
                  }
                }
                if (state.ecosystem.unreadNotificationsCount > 0) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .offset(x = (-2).dp, y = 2.dp)
                      .size(12.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primary)
                      .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                  )
                }
              }

              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                  .size(42.dp)
                  .bounceClick {
                    onToggleThemeQuick(if (isDarkThemeActive) ThemePreference.LIGHT else ThemePreference.DARK)
                  }
                  .testTag("quick_theme_toggle"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = if (isDarkThemeActive) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle light or dark theme",
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            SyncPulsePill(
              isSyncing = state.isSyncing,
              isRealtimeEnabled = state.session.syncIntervalSeconds > 0,
              lastSyncMs = state.session.lastSyncTimestampMs,
              isOnline = state.isOnline,
            )
            Surface(
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              modifier = Modifier
                .bounceClick {
                  onSyncNow()
                  onRefreshEcosystem()
                }
                .testTag("sync_now_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Sync,
                  contentDescription = "Sync now",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Sync Now",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }

      item(key = "ios_search_bar") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          IosPillSearchBar(
            query = state.searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Search repos or paste GitHub URL...",
            onSubmit = {
              if (parsedSearchUrl != null) {
                onOpenRepoWithTarget(parsedSearchUrl)
              } else if (state.searchQuery.isNotBlank()) {
                onSearchGlobal(state.searchQuery)
                showGlobalSearchDialog = true
              }
            },
            trailingSlot = {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                  .padding(start = 6.dp)
                  .bounceClick {
                    if (state.searchQuery.isNotBlank()) {
                      onSearchGlobal(state.searchQuery)
                    }
                    showGlobalSearchDialog = true
                  }
                  .testTag("open_global_search_pill"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = "Explore global GitHub or open URL",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Global / URL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            },
            modifier = Modifier.testTag("search_repos_input"),
          )

          AnimatedVisibility(visible = parsedSearchUrl != null) {
            parsedSearchUrl?.let { target ->
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                  .testTag("dashboard_url_direct_card"),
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
                      text = "GitHub Repo: ${target.fullName}" +
                        (target.branch?.let { " ($it)" } ?: ""),
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                      fontWeight = FontWeight.Bold,
                      fontFamily = JetBrainsMonoFamily,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                  }
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    FilledTonalButton(
                      onClick = { onOpenRepoWithTarget(target) },
                      shape = RoundedCornerShape(50),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_url_view_button"),
                    ) {
                      Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("View", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                      onClick = {
                        val branch = target.branch ?: "HEAD"
                        pendingUrlDownload = Triple(target.owner, target.repo, branch)
                        requestNotifThen {
                          urlZipLauncher.launch("${target.repo}_${branch}.zip")
                        }
                      },
                      shape = RoundedCornerShape(50),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_url_download_button"),
                    ) {
                      Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("ZIP", style = MaterialTheme.typography.labelSmall)
                    }
                    if (isTokenAuth) {
                      Button(
                        onClick = { onForkGlobalRepo(target.owner, target.repo) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                          .weight(1f)
                          .testTag("dashboard_url_fork_button"),
                      ) {
                        Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(15.dp))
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

      if (activeApkBuilds.isNotEmpty()) {
        item(key = "home_live_apk_build_banner") {
          val leadBuild = activeApkBuilds.last()
          val buildOwner = leadBuild.sourceDestination.owner
          val buildRepo = leadBuild.sourceDestination.repo
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
              .testTag("home_active_apk_build_card"),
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
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.size(38.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.Android,
                      contentDescription = "APK build in progress",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = leadBuild.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = leadBuild.stageDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Surface(
                  shape = RoundedCornerShape(50),
                  color = MaterialTheme.colorScheme.primary,
                ) {
                  Text(
                    text = "${leadBuild.progressPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
              LinearProgressIndicator(
                progress = { (leadBuild.progressPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(50)),
              )
              if (!buildOwner.isNullOrBlank() && !buildRepo.isNullOrBlank()) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "Silent background download • Popup on completion",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                  )
                  FilledTonalButton(
                    onClick = { onOpenRepoApkBuilder(buildOwner, buildRepo) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("home_open_active_build_button"),
                  ) {
                    Text("Open APK & CI")
                  }
                }
              }
            }
          }
        }
      }

      if (state.readyInstallApks.isNotEmpty()) {
        item(key = "home_ready_apks_card") {
          val leadApk = state.readyInstallApks.first()
          val extraApks = state.readyInstallApks.drop(1).take(2)
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.38f), RoundedCornerShape(24.dp))
              .testTag("home_ready_apk_card"),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.Android,
                      contentDescription = "Downloaded APK ready",
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = "APK Ready to Install",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (state.readyInstallApks.size > 1) {
                      Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                      ) {
                        Text(
                          text = "${state.readyInstallApks.size}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                      }
                    }
                  }
                  Text(
                    text = buildString {
                      append(leadApk.appLabel)
                      if (leadApk.versionName.isNotBlank()) append(" • v${leadApk.versionName}")
                      append(" • ${ApkInstallerHelper.formatBytes(leadApk.sizeBytes)}")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = buildString {
                      if (!leadApk.owner.isNullOrBlank() && !leadApk.repo.isNullOrBlank()) {
                        append("${leadApk.owner}/${leadApk.repo} • ")
                      }
                      append(leadApk.fileName)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { onDismissReadyApk(leadApk) },
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("home_dismiss_ready_apk_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss APK install card",
                  )
                }
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Button(
                  onClick = { onInstallReadyApk(leadApk.file) },
                  shape = RoundedCornerShape(50),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("home_install_apk_button"),
                ) {
                  Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Install APK")
                }
                if (!leadApk.owner.isNullOrBlank() && !leadApk.repo.isNullOrBlank()) {
                  OutlinedButton(
                    onClick = { onOpenRepoApkBuilder(leadApk.owner, leadApk.repo) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("home_open_apk_repo_button"),
                  ) {
                    Text("APK & CI")
                  }
                }
              }

              extraApks.forEach { extra ->
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = buildString {
                          append(extra.appLabel)
                          if (!extra.repo.isNullOrBlank()) append(" (${extra.repo})")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${extra.fileName} • ${ApkInstallerHelper.formatBytes(extra.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    FilledTonalButton(
                      onClick = { onInstallReadyApk(extra.file) },
                      shape = RoundedCornerShape(50),
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                      Text("Install")
                    }
                  }
                }
              }
            }
          }
        }
      }

      item(key = "bento_hero_grid") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            BentoHeroCard(
              title = "Gists &\nSnippets",
              subtitle = "Cloud code vault",
              badgeText = "${state.ecosystem.gists.size} gists",
              actionIcon = Icons.Rounded.Code,
              isDarkHero = true,
              onClick = {
                onRefreshEcosystem()
                showGistsDialog = true
              },
              modifier = Modifier
                .weight(1f)
                .testTag("bento_gists_card"),
            )
            BentoHeroCard(
              title = "Explore\nGitHub",
              subtitle = "$totalStars ★ • ${state.repos.size} repos",
              badgeText = "Search & URL",
              actionIcon = Icons.Rounded.Explore,
              isDarkHero = false,
              onClick = { showGlobalSearchDialog = true },
              modifier = Modifier
                .weight(1f)
                .testTag("bento_explore_card"),
            )
          }

          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            item(key = "summary_public") {
              FilterChip(
                selected = state.selectedFilter == RepoFilter.PUBLIC,
                onClick = {
                  onFilterSelect(
                    if (state.selectedFilter == RepoFilter.PUBLIC) RepoFilter.ALL else RepoFilter.PUBLIC,
                  )
                },
                shape = RoundedCornerShape(50),
                leadingIcon = {
                  Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                label = { Text("Public ($publicCount)") },
                modifier = Modifier.testTag("summary_chip_public"),
              )
            }
            item(key = "summary_private") {
              FilterChip(
                selected = state.selectedFilter == RepoFilter.PRIVATE,
                onClick = {
                  onFilterSelect(
                    if (state.selectedFilter == RepoFilter.PRIVATE) RepoFilter.ALL else RepoFilter.PRIVATE,
                  )
                },
                shape = RoundedCornerShape(50),
                leadingIcon = {
                  Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                label = { Text("Private ($privateCount)") },
                modifier = Modifier.testTag("summary_chip_private"),
              )
            }
            item(key = "summary_offline") {
              FilterChip(
                selected = state.selectedFilter == RepoFilter.OFFLINE,
                onClick = {
                  onFilterSelect(
                    if (state.selectedFilter == RepoFilter.OFFLINE) RepoFilter.ALL else RepoFilter.OFFLINE,
                  )
                },
                shape = RoundedCornerShape(50),
                leadingIcon = {
                  Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                label = { Text("Offline ($offlineCount)") },
                modifier = Modifier.testTag("summary_chip_offline"),
              )
            }
            item(key = "shortcut_open_link") {
              FilledTonalButton(
                onClick = onOpenLinkDialog,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.testTag("dashboard_open_link_button"),
              ) {
                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Open Link", style = MaterialTheme.typography.labelMedium)
              }
            }
            if (isTokenAuth) {
              item(key = "shortcut_web_deploy") {
                FilledTonalButton(
                  onClick = { onOpenWebDeploy(false) },
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                  modifier = Modifier.testTag("dashboard_web_deploy_button"),
                ) {
                  Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(5.dp))
                  Text("Web Deploy", style = MaterialTheme.typography.labelMedium)
                }
              }
              item(key = "shortcut_html_deploy") {
                OutlinedButton(
                  onClick = { onOpenWebDeploy(true) },
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                  modifier = Modifier.testTag("dashboard_html_deploy_button"),
                ) {
                  Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(5.dp))
                  Text("Deploy HTML", style = MaterialTheme.typography.labelMedium)
                }
              }
            }
          }
        }
      }

      item(key = "sheet_section_header") {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.outlineVariant),
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Your Projects",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Box {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                  .bounceClick { showSortMenu = true }
                  .testTag("sort_repos_button"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Sort repositories",
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(5.dp))
                  Text(
                    text = state.selectedSort.label.substringBefore(" "),
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
              }
              DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false },
              ) {
                RepoSort.entries.forEach { sortOption ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = sortOption.label,
                        fontWeight = if (state.selectedSort == sortOption) FontWeight.Bold else FontWeight.Normal,
                      )
                    },
                    onClick = {
                      onSortSelect(sortOption)
                      showSortMenu = false
                    },
                  )
                }
              }
            }
          }

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RepoFilter.entries) { filter ->
              FilterChip(
                selected = state.selectedFilter == filter,
                onClick = { onFilterSelect(filter) },
                shape = RoundedCornerShape(50),
                label = { Text(filter.label) },
                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
              )
            }
          }
        }
      }

      if (state.filteredRepos.isEmpty()) {
        item(key = "empty_repos") {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.padding(24.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_empty_repos_1796898727444),
                contentDescription = "No repositories found",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(165.dp)
                  .clip(RoundedCornerShape(18.dp)),
              )
              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = if (state.repos.isEmpty()) "No Repositories Yet" else "No Matching Repositories",
                style = MaterialTheme.typography.titleMedium,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = if (state.repos.isEmpty()) {
                  "Create a new repository or import a local ZIP project from the Transfer tab."
                } else {
                  "Try clearing your search or switching the visibility filter."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        featuredRepo?.let { featured ->
          item(key = "featured_sky_card_${featured.id}") {
            val featuredReadyApk = state.readyInstallApks.firstOrNull {
              it.owner.equals(featured.ownerLogin, ignoreCase = true) &&
                it.repo.equals(featured.name, ignoreCase = true)
            }
            val featuredActiveBuild = activeApkBuilds.lastOrNull {
              it.sourceDestination.owner.equals(featured.ownerLogin, ignoreCase = true) &&
                it.sourceDestination.repo.equals(featured.name, ignoreCase = true)
            }
            SkyHighlightFeaturedCard(
              title = featured.name,
              subtitle = featured.description.ifBlank { "${featured.ownerLogin}/${featured.name}" },
              chipPrimary = featured.defaultBranch,
              chipSecondary = buildString {
                if (featured.language.isNotBlank()) append("${featured.language} • ")
                append("★ ${featured.starsCount}")
                if (featured.fullName in state.offlineRepoKeys) append(" • Offline")
              },
              actionIcon = Icons.AutoMirrored.Rounded.ArrowForward,
              onClick = { onOpenRepo(featured.ownerLogin, featured.name) },
              quickActionContent = if (isTokenAuth && featured.canPush) {
                {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    when {
                      featuredReadyApk != null -> {
                        Button(
                          onClick = { onInstallReadyApk(featuredReadyApk.file) },
                          shape = RoundedCornerShape(50),
                          modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("featured_install_apk_button"),
                        ) {
                          Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text("Install APK", maxLines = 1)
                        }
                        FilledTonalButton(
                          onClick = {
                            requestNotifThen {
                              onBuildAndInstallRepo(featured.ownerLogin, featured.name, featured.defaultBranch)
                            }
                          },
                          shape = RoundedCornerShape(50),
                          modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("featured_rebuild_apk_button"),
                        ) {
                          Icon(Icons.Rounded.Sync, contentDescription = "Rebuild APK", modifier = Modifier.size(16.dp))
                          Spacer(modifier = Modifier.width(4.dp))
                          Text("Rebuild", maxLines = 1)
                        }
                      }
                      featuredActiveBuild != null -> {
                        FilledTonalButton(
                          onClick = { onOpenRepoApkBuilder(featured.ownerLogin, featured.name) },
                          shape = RoundedCornerShape(50),
                          modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("featured_build_progress_button"),
                        ) {
                          Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(
                            text = "Building ${featuredActiveBuild.progressPercent}% • View",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      else -> {
                        Button(
                          onClick = {
                            requestNotifThen {
                              onBuildAndInstallRepo(featured.ownerLogin, featured.name, featured.defaultBranch)
                            }
                          },
                          shape = RoundedCornerShape(50),
                          modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("featured_build_install_button"),
                        ) {
                          Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text("Build & Install APK", maxLines = 1)
                        }
                      }
                    }
                  }
                }
              } else {
                null
              },
              modifier = Modifier.testTag("featured_repo_card"),
            )
          }
        }

        items(
          items = remainingRepos,
          key = { it.id },
        ) { repo ->
          val repoReadyApk = state.readyInstallApks.firstOrNull {
            it.owner.equals(repo.ownerLogin, ignoreCase = true) &&
              it.repo.equals(repo.name, ignoreCase = true)
          }
          val repoActiveBuild = activeApkBuilds.lastOrNull {
            it.sourceDestination.owner.equals(repo.ownerLogin, ignoreCase = true) &&
              it.sourceDestination.repo.equals(repo.name, ignoreCase = true)
          }
          RepoCard(
            repo = repo,
            isPinned = repo.fullName in state.session.pinnedRepos,
            isOfflineCached = repo.fullName in state.offlineRepoKeys,
            canWrite = isTokenAuth,
            readyApk = repoReadyApk,
            activeBuild = repoActiveBuild,
            onClick = { onOpenRepo(repo.ownerLogin, repo.name) },
            onToggleStar = { onToggleStar(repo.fullName) },
            onTogglePin = { onTogglePinWidget(repo.fullName) },
            onRequestDelete = { repoToDelete = repo },
            onBuildAndInstall = {
              requestNotifThen {
                onBuildAndInstallRepo(repo.ownerLogin, repo.name, repo.defaultBranch)
              }
            },
            onInstallReadyApk = onInstallReadyApk,
            onOpenApkCi = { onOpenRepoApkBuilder(repo.ownerLogin, repo.name) },
            modifier = Modifier.animateItem(),
          )
        }
      }
    }
    }
  }

  if (showCreateDialog) {
    CreateRepoDialog(
      onDismiss = { showCreateDialog = false },
      onCreate = { name, desc, isPrivate, autoInit, gitignore, license ->
        showCreateDialog = false
        onCreateRepo(name, desc, isPrivate, autoInit, gitignore, license)
      },
    )
  }

  repoToDelete?.let { target ->
    ConfirmDeleteRepoDialog(
      fullName = target.fullName,
      quickConfirmOnly = state.session.directDeleteEnabled,
      onDismiss = { repoToDelete = null },
      onConfirmDelete = {
        repoToDelete = null
        onDeleteRepo(target.ownerLogin, target.name)
      },
    )
  }

  if (showAccountSheet) {
    AccountSwitcherSheet(
      accounts = state.session.savedAccounts,
      activeAccountKey = state.session.activeAccountKey,
      onDismiss = { showAccountSheet = false },
      onSwitchAccount = onSwitchAccount,
      onRemoveAccount = onRemoveAccount,
      onAddAccount = onAddAccount,
      onOpenSetupGuide = { showSetupGuide = true },
      onManageAccountToken = { account ->
        updateTokenError = null
        tokenTargetAccount = account
      },
    )
  }

  tokenTargetAccount?.let { target ->
    ChangeTokenDialog(
      targetAccount = target,
      isSaving = isUpdatingToken,
      errorMessage = updateTokenError,
      onConfirmChange = { newToken ->
        isUpdatingToken = true
        updateTokenError = null
        onUpdateAccountToken(target.accountKey, newToken) { ok, err ->
          isUpdatingToken = false
          if (ok) {
            tokenTargetAccount = null
          } else {
            updateTokenError = err ?: "Could not verify new token"
          }
        }
      },
      onDismiss = { if (!isUpdatingToken) tokenTargetAccount = null },
    )
  }

  if (showSetupGuide) {
    SetupGuideModal(
      onDismiss = { showSetupGuide = false },
      onTryTokenTab = {
        showSetupGuide = false
        onAddAccount()
      },
    )
  }

  if (showNotificationsDialog) {
    NotificationsInboxDialog(
      notifications = state.ecosystem.notifications,
      isTokenAuth = isTokenAuth,
      isLoading = state.ecosystem.isLoadingEcosystem,
      oauthScopes = state.session.oauthScopes,
      onRefresh = onRefreshEcosystem,
      onMarkRead = onMarkNotificationRead,
      onMarkAllRead = onMarkAllNotificationsRead,
      onOpenRepo = onOpenRepo,
      onDismiss = { showNotificationsDialog = false },
    )
  }

  if (showGistsDialog) {
    GistsStudioDialog(
      gists = state.ecosystem.gists,
      canWrite = isTokenAuth,
      isLoading = state.ecosystem.isLoadingEcosystem || state.isLoading,
      statusMessage = state.ecosystem.gistStatusMessage,
      errorMessage = state.ecosystem.gistErrorMessage,
      onClearMessages = onClearGistMessages,
      onRefresh = onRefreshEcosystem,
      onOpenGistDetail = onLoadGistDetail,
      onCreateGist = onCreateGist,
      onUpdateGist = onUpdateGist,
      onDeleteGist = onDeleteGist,
      onDismiss = { showGistsDialog = false },
    )
  }

  if (showGlobalSearchDialog) {
    GlobalSearchDialog(
      results = state.ecosystem.globalSearchResults,
      isSearching = state.ecosystem.isSearchingGlobal,
      canFork = isTokenAuth,
      onSearch = onSearchGlobal,
      onOpenRepo = onOpenRepo,
      onForkRepo = onForkGlobalRepo,
      onDownloadRepoZip = onDownloadRepoZip,
      onDismiss = { showGlobalSearchDialog = false },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoCard(
  repo: CachedRepoEntity,
  isPinned: Boolean,
  isOfflineCached: Boolean,
  canWrite: Boolean,
  readyApk: ReadyApkItem? = null,
  activeBuild: ActiveTransferStatus? = null,
  onClick: () -> Unit,
  onToggleStar: () -> Unit,
  onTogglePin: () -> Unit,
  onRequestDelete: () -> Unit,
  onBuildAndInstall: () -> Unit = {},
  onInstallReadyApk: (File) -> Unit = {},
  onOpenApkCi: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val starScale by animateFloatAsState(
    targetValue = if (repo.isStarred) 1.18f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "star_bounce",
  )

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shadowElevation = 2.dp,
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
      .bounceClick(onClick = onClick)
      .testTag("repo_card_${repo.name}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = repo.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "${repo.ownerLogin}/${repo.name}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onTogglePin,
            modifier = Modifier.size(36.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PushPin,
              contentDescription = if (isPinned) "Unpin from widget" else "Pin to home widget",
              tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(19.dp),
            )
          }
          if (canWrite) {
            IconButton(
              onClick = onToggleStar,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = if (repo.isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                contentDescription = if (repo.isStarred) "Unstar" else "Star",
                tint = if (repo.isStarred) StarGoldColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                  .size(20.dp)
                  .scale(starScale),
              )
            }
            if (repo.canAdmin) {
              IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(36.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = "Delete repository",
                  tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp),
      ) {
        VisibilityBadge(isPrivate = repo.isPrivate)
        if (isOfflineCached) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CloudDone,
                contentDescription = "Available offline",
                tint = SyncActiveColor,
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Offline",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = repo.defaultBranch,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
      }

      AnimatedVisibility(visible = repo.description.isNotBlank()) {
        ExpandableTextBlock(
          text = repo.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          collapsedLines = 2,
          modifier = Modifier.padding(top = 6.dp),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (repo.language.isNotBlank()) {
          LanguageDotLabel(language = repo.language)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = StarGoldColor,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = repo.starsCount.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.CallSplit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = repo.forksCount.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (repo.openIssuesCount > 0) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.BugReport,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = repo.openIssuesCount.toString(),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
          text = formatIsoDateShort(repo.pushedAt),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (canWrite && repo.canPush) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          when {
            readyApk != null -> {
              Button(
                onClick = { onInstallReadyApk(readyApk.file) },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("repo_install_apk_${repo.name}"),
              ) {
                Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Install APK", maxLines = 1)
              }
              OutlinedButton(
                onClick = onBuildAndInstall,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("repo_rebuild_apk_${repo.name}"),
              ) {
                Icon(Icons.Rounded.Sync, contentDescription = "Rebuild APK", modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rebuild", maxLines = 1)
              }
            }
            activeBuild != null -> {
              FilledTonalButton(
                onClick = onOpenApkCi,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("repo_building_apk_${repo.name}"),
              ) {
                Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Building ${activeBuild.progressPercent}% • View",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            else -> {
              FilledTonalButton(
                onClick = onBuildAndInstall,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("repo_build_install_${repo.name}"),
              ) {
                Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Build & Install APK", maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}
