package com.jhdev.github.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.remote.GitHubOrgDto
import com.jhdev.github.ui.components.ExpandableTextBlock
import com.jhdev.github.ui.components.bounceClick
import com.jhdev.github.ui.state.AccessCenterUiState
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.WarningAmberColor
import com.jhdev.github.util.GitHubScopeCatalog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccessCenterDialog(
  oauthScopes: String,
  orgs: List<GitHubOrgDto>,
  isTokenAuth: Boolean,
  accessState: AccessCenterUiState,
  initialOrgFilter: String? = null,
  onLoadData: () -> Unit,
  onChangeTokenClick: () -> Unit,
  onAddSshKey: (title: String, key: String) -> Unit,
  onDeleteSshKey: (Long) -> Unit,
  onAddSshSigningKey: (title: String, key: String) -> Unit,
  onDeleteSshSigningKey: (Long) -> Unit,
  onDeleteGpgKey: (Long) -> Unit,
  onStartCodespace: (String) -> Unit,
  onStopCodespace: (String) -> Unit,
  onLoadPackages: (String) -> Unit,
  onDeletePackage: (packageType: String, packageName: String) -> Unit,
  onLoadOrgRepos: (String) -> Unit,
  onOpenRepo: (owner: String, repo: String) -> Unit,
  onClearMessages: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val tabs = listOf("Scopes & Email", "Security Keys", "Codespaces", "Packages & Orgs")
  val pagerState = rememberPagerState(initialPage = if (!initialOrgFilter.isNullOrBlank()) 3 else 0) {
    tabs.size
  }
  var addKeyMode by remember { mutableStateOf<String?>(null) } // "ssh" or "signing"
  var isPullRefreshing by remember { mutableStateOf(false) }

  LaunchedEffect(isPullRefreshing, accessState.isLoading, accessState.isBusy) {
    if (isPullRefreshing && !accessState.isLoading && !accessState.isBusy) {
      delay(250)
      isPullRefreshing = false
    }
  }

  LaunchedEffect(isTokenAuth) {
    if (isTokenAuth) {
      onLoadData()
    }
  }
  LaunchedEffect(initialOrgFilter) {
    if (!initialOrgFilter.isNullOrBlank()) {
      pagerState.scrollToPage(3)
      if (isTokenAuth) {
        onLoadOrgRepos(initialOrgFilter)
      }
    }
  }

  val grantedSet = remember(oauthScopes) { GitHubScopeCatalog.parseGrantedScopes(oauthScopes) }
  val grantedCount = remember(oauthScopes) { GitHubScopeCatalog.countGrantedCatalogScopes(oauthScopes) }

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
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_access_center_button")) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Access Center")
            }
          },
          title = {
            Column {
              Text("Full Access & Security Center", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (isTokenAuth) "$grantedCount/${GitHubScopeCatalog.FULL_ACCESS_SCOPES.size} scopes active"
                else "Read-only Explorer mode",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          },
          actions = {
            if (isTokenAuth) {
              IconButton(onClick = onLoadData) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh access data")
              }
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
        if (accessState.isLoading || accessState.isBusy) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        val banner = accessState.errorMessage ?: accessState.statusMessage
        if (!banner.isNullOrBlank()) {
          val isErr = accessState.errorMessage != null
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isErr) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Text(
                text = banner,
                style = MaterialTheme.typography.bodySmall,
                color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = onClearMessages, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
              }
            }
          }
        }

        PrimaryScrollableTabRow(selectedTabIndex = pagerState.currentPage, edgePadding = 12.dp) {
          tabs.forEachIndexed { idx, label ->
            Tab(
              selected = pagerState.currentPage == idx,
              onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
              text = { Text(label, maxLines = 1) },
            )
          }
        }

        HorizontalPager(
          state = pagerState,
          modifier = Modifier
            .fillMaxSize()
            .testTag("access_center_pager"),
        ) { pageIdx ->
          PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = {
              if (isTokenAuth) {
                isPullRefreshing = true
                onLoadData()
              }
            },
            modifier = Modifier.fillMaxSize(),
          ) {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              when (pageIdx) {
            0 -> {
              item(key = "scope_upgrade_banner") {
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp),
                  ) {
                    Text("Token Scope Coverage ($grantedCount/${GitHubScopeCatalog.FULL_ACCESS_SCOPES.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                      text = "Active token scopes: ${oauthScopes.ifBlank { "None reported (Fine-grained / public)" }}",
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMonoFamily,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                      Button(
                        onClick = {
                          runCatching {
                            context.startActivity(
                              Intent(Intent.ACTION_VIEW, Uri.parse(GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL)),
                            )
                          }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                      ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("New Full Token", maxLines = 1)
                      }
                      if (isTokenAuth) {
                        OutlinedButton(
                          onClick = onChangeTokenClick,
                          shape = RoundedCornerShape(50),
                          modifier = Modifier.weight(1f),
                        ) {
                          Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                          Spacer(modifier = Modifier.width(5.dp))
                          Text("Change Token", maxLines = 1)
                        }
                      }
                    }
                  }
                }
              }

              item(key = "account_emails_section") {
                AccessSectionCard(title = "Verified GitHub Emails (user:email)", warning = accessState.sectionWarnings["emails"]) {
                  if (accessState.emails.isEmpty()) {
                    Text(
                      text = "No email addresses returned yet.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    accessState.emails.forEach { email ->
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                          Icon(Icons.Rounded.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                          Spacer(modifier = Modifier.width(8.dp))
                          SelectionContainer {
                            Text(email.email, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFamily)
                          }
                        }
                        Surface(
                          shape = RoundedCornerShape(50),
                          color = if (email.primary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                          Text(
                            text = buildString {
                              if (email.primary) append("Primary")
                              else append(if (email.verified) "Verified" else "Unverified")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                          )
                        }
                      }
                    }
                  }
                }
              }

              item(key = "scope_matrix") {
                AccessSectionCard(title = "All 21 Classic Scopes Checklist") {
                  GitHubScopeCatalog.ALL_SCOPE_INFO.forEach { info ->
                    val granted = GitHubScopeCatalog.isScopeGranted(grantedSet, info.scope)
                    Row(
                      verticalAlignment = Alignment.Top,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    ) {
                      Icon(
                        imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (granted) SyncActiveColor else WarningAmberColor,
                        modifier = Modifier.size(18.dp),
                      )
                      Column(modifier = Modifier.weight(1f)) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween,
                          modifier = Modifier.fillMaxWidth(),
                        ) {
                          Text(
                            text = info.scope,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.primary,
                          )
                          Text(
                            text = if (granted) "Granted" else "Not granted",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (granted) SyncActiveColor else WarningAmberColor,
                            fontWeight = FontWeight.SemiBold,
                          )
                        }
                        Text(info.description, style = MaterialTheme.typography.bodySmall)
                        Text(
                          text = "App: ${info.appFeature}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
              }
            }

            1 -> {
              item(key = "ssh_public_keys") {
                AccessSectionCard(
                  title = "SSH Public Keys (${accessState.sshKeys.size})",
                  warning = accessState.sectionWarnings["ssh"],
                  headerAction = {
                    if (isTokenAuth) {
                      FilledTonalButton(
                        onClick = { addKeyMode = "ssh" },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                      ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add SSH", style = MaterialTheme.typography.labelSmall)
                      }
                    }
                  },
                ) {
                  if (accessState.sshKeys.isEmpty()) {
                    Text("No SSH public keys found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  } else {
                    accessState.sshKeys.forEach { key ->
                      KeyItemRow(
                        title = key.title.ifBlank { "SSH Key #${key.id}" },
                        fingerprint = key.key.take(42) + if (key.key.length > 42) "..." else "",
                        onDelete = { onDeleteSshKey(key.id) },
                      )
                    }
                  }
                }
              }

              item(key = "ssh_signing_keys") {
                AccessSectionCard(
                  title = "SSH Signing Keys (${accessState.sshSigningKeys.size})",
                  warning = accessState.sectionWarnings["signing"],
                  headerAction = {
                    if (isTokenAuth) {
                      FilledTonalButton(
                        onClick = { addKeyMode = "signing" },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                      ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Signing", style = MaterialTheme.typography.labelSmall)
                      }
                    }
                  },
                ) {
                  if (accessState.sshSigningKeys.isEmpty()) {
                    Text("No SSH signing keys found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  } else {
                    accessState.sshSigningKeys.forEach { key ->
                      KeyItemRow(
                        title = key.title.ifBlank { "Signing Key #${key.id}" },
                        fingerprint = key.key.take(42) + if (key.key.length > 42) "..." else "",
                        onDelete = { onDeleteSshSigningKey(key.id) },
                      )
                    }
                  }
                }
              }

              item(key = "gpg_keys") {
                AccessSectionCard(
                  title = "GPG Verification Keys (${accessState.gpgKeys.size})",
                  warning = accessState.sectionWarnings["gpg"],
                ) {
                  if (accessState.gpgKeys.isEmpty()) {
                    Text("No GPG keys found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  } else {
                    accessState.gpgKeys.forEach { gpg ->
                      KeyItemRow(
                        title = gpg.emails.firstOrNull()?.email ?: "GPG Key",
                        fingerprint = "ID: ${gpg.keyId} • Sign=${gpg.canSign}",
                        onDelete = { onDeleteGpgKey(gpg.id) },
                      )
                    }
                  }
                }
              }
            }

            2 -> {
              item(key = "codespaces_section") {
                AccessSectionCard(
                  title = "GitHub Codespaces (${accessState.codespaces.size})",
                  warning = accessState.sectionWarnings["codespaces"],
                ) {
                  if (accessState.codespaces.isEmpty()) {
                    Text(
                      text = "No active or stopped Codespaces on this account.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    accessState.codespaces.forEach { cs ->
                      val isRunning = cs.state.equals("Available", ignoreCase = true)
                      Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                          .fillMaxWidth()
                          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                      ) {
                        Column(
                          verticalArrangement = Arrangement.spacedBy(6.dp),
                          modifier = Modifier.padding(12.dp),
                        ) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                          ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                              Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                              Spacer(modifier = Modifier.width(8.dp))
                              Column {
                                Text(cs.displayName ?: cs.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                  text = cs.repository?.fullName.orEmpty(),
                                  style = MaterialTheme.typography.labelSmall,
                                  fontFamily = JetBrainsMonoFamily,
                                  color = MaterialTheme.colorScheme.primary,
                                )
                              }
                            }
                            Surface(
                              shape = RoundedCornerShape(50),
                              color = if (isRunning) SyncActiveColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                              Text(
                                text = cs.state.ifBlank { "Unknown" },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRunning) SyncActiveColor else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                              )
                            }
                          }
                          if (!cs.machine?.displayName.isNullOrBlank()) {
                            Text(
                              text = cs.machine?.displayName.orEmpty(),
                              style = MaterialTheme.typography.bodySmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                          }
                          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                              onClick = { if (isRunning) onStopCodespace(cs.name) else onStartCodespace(cs.name) },
                              enabled = !accessState.isBusy,
                              shape = RoundedCornerShape(50),
                              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                              modifier = Modifier.height(36.dp),
                            ) {
                              Icon(
                                imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                              )
                              Spacer(modifier = Modifier.width(4.dp))
                              Text(if (isRunning) "Stop" else "Start", style = MaterialTheme.typography.labelSmall)
                            }
                            if (cs.webUrl.isNotBlank()) {
                              OutlinedButton(
                                onClick = {
                                  runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cs.webUrl))) }
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(36.dp),
                              ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open", style = MaterialTheme.typography.labelSmall)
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

            else -> {
              item(key = "packages_section") {
                val packageTypes = listOf("container", "npm", "maven", "docker", "nuget", "rubygems")
                AccessSectionCard(
                  title = "GitHub Packages (${accessState.packages.size})",
                  warning = accessState.sectionWarnings["packages"],
                ) {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                  ) {
                    packageTypes.forEach { pkgType ->
                      FilterChip(
                        selected = accessState.selectedPackageType == pkgType,
                        onClick = { onLoadPackages(pkgType) },
                        label = { Text(pkgType) },
                      )
                    }
                  }
                  if (accessState.packages.isEmpty()) {
                    Text(
                      text = "No '${accessState.selectedPackageType}' packages found.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    accessState.packages.forEach { pkg ->
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                          .fillMaxWidth()
                          .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
                          .padding(horizontal = 12.dp, vertical = 8.dp),
                      ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                          Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                          Spacer(modifier = Modifier.width(8.dp))
                          Column {
                            Text(pkg.name, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily)
                            Text("${pkg.packageType} • ${pkg.visibility}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                          }
                        }
                        IconButton(onClick = { onDeletePackage(pkg.packageType, pkg.name) }) {
                          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete package", tint = MaterialTheme.colorScheme.error)
                        }
                      }
                    }
                  }
                }
              }

              item(key = "orgs_section") {
                AccessSectionCard(
                  title = "Organizations (${orgs.size})",
                  warning = accessState.sectionWarnings["org_repos"],
                ) {
                  if (orgs.isEmpty()) {
                    Text(
                      text = "No organizations linked to this account yet.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      orgs.forEach { org ->
                        FilterChip(
                          selected = accessState.selectedOrgName == org.login,
                          onClick = { onLoadOrgRepos(org.login) },
                          label = { Text(org.login, fontFamily = JetBrainsMonoFamily) },
                        )
                      }
                    }
                    if (!accessState.selectedOrgName.isNullOrBlank()) {
                      Spacer(modifier = Modifier.height(6.dp))
                      Text(
                        text = "${accessState.selectedOrgName} Repositories (${accessState.orgRepos.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                      )
                      accessState.orgRepos.forEach { repo: CachedRepoEntity ->
                        Surface(
                          shape = RoundedCornerShape(12.dp),
                          color = MaterialTheme.colorScheme.surfaceContainerLow,
                          modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick {
                              onDismiss()
                              onOpenRepo(repo.ownerLogin, repo.name)
                            },
                        ) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                          ) {
                            Text(
                              text = repo.name,
                              style = MaterialTheme.typography.bodyMedium,
                              color = MaterialTheme.colorScheme.onSurface,
                              fontFamily = JetBrainsMonoFamily,
                              maxLines = 1,
                              overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                              modifier = Modifier.weight(1f),
                            )
                            Text(
                              text = if (repo.isPrivate) "Private" else "Public",
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.primary,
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
      }
    }
  }
  }

  addKeyMode?.let { mode ->
    var title by remember { mutableStateOf("") }
    var publicKey by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { addKeyMode = null },
      title = { Text(if (mode == "signing") "Add SSH Signing Key" else "Add SSH Public Key") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Key Title") },
            placeholder = { Text("Android Phone / Termux") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = publicKey,
            onValueChange = { publicKey = it },
            label = { Text("Public Key (ssh-ed25519 / ssh-rsa ...)") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (mode == "signing") onAddSshSigningKey(title, publicKey) else onAddSshKey(title, publicKey)
            addKeyMode = null
          },
          enabled = title.isNotBlank() && publicKey.isNotBlank(),
        ) {
          Text("Add Key")
        }
      },
      dismissButton = {
        TextButton(onClick = { addKeyMode = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun AccessSectionCard(
  title: String,
  warning: String? = null,
  headerAction: @Composable (() -> Unit)? = null,
  content: @Composable () -> Unit,
) {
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
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        headerAction?.invoke()
      }
      if (!warning.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = warning,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
      content()
    }
  }
}

@Composable
private fun KeyItemRow(
  title: String,
  fingerprint: String,
  onDelete: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Text(
          text = fingerprint,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
      }
    }
    IconButton(onClick = onDelete) {
      Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete $title", tint = MaterialTheme.colorScheme.error)
    }
  }
}
