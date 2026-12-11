package com.jhdev.github.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.SavedAccount
import com.jhdev.github.ui.components.AccountSwitcherSheet
import com.jhdev.github.ui.components.ChangeTokenDialog
import com.jhdev.github.ui.components.CustomThemeColorDialog
import com.jhdev.github.ui.components.ExpandableTextBlock
import com.jhdev.github.ui.components.IosGroupedRow
import com.jhdev.github.ui.components.MonthlyContributionTracker
import com.jhdev.github.ui.components.SavedAccountRow
import com.jhdev.github.ui.components.SetupGuideModal
import com.jhdev.github.ui.components.TokenApiVaultCard
import com.jhdev.github.ui.state.AccessCenterUiState
import com.jhdev.github.ui.state.MainUiState
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.ui.theme.ThemeColorPresets
import com.jhdev.github.ui.theme.ThemePreference
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.widget.RepoPulseWidgetReceiver
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndWidgetsScreen(
  state: MainUiState,
  onThemeChange: (ThemePreference) -> Unit,
  onDynamicColorChange: (Boolean) -> Unit,
  onThemeSeedColorChange: (Int) -> Unit = {},
  onSyncIntervalChange: (Int) -> Unit,
  onDirectDeleteChange: (Boolean) -> Unit,
  onDirectHomeOnLaunchChange: (Boolean) -> Unit = {},
  onTogglePinWidgetRepo: (String) -> Unit,
  onOpenRepo: (owner: String, repo: String) -> Unit,
  onSwitchAccount: (String) -> Unit,
  onRemoveAccount: (String) -> Unit,
  onAddAccount: () -> Unit,
  onSignOut: () -> Unit,
  onShowMessage: (String) -> Unit,
  errorLogsCount: Int = 0,
  onOpenErrorLogs: () -> Unit = {},
  accessState: AccessCenterUiState = AccessCenterUiState(),
  onUpdateAccountToken: (accountKey: String?, newToken: String, onDone: (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> },
  onLoadAccessData: () -> Unit = {},
  onAddSshKey: (title: String, key: String) -> Unit = { _, _ -> },
  onDeleteSshKey: (Long) -> Unit = {},
  onAddSshSigningKey: (title: String, key: String) -> Unit = { _, _ -> },
  onDeleteSshSigningKey: (Long) -> Unit = {},
  onDeleteGpgKey: (Long) -> Unit = {},
  onStartCodespace: (String) -> Unit = {},
  onStopCodespace: (String) -> Unit = {},
  onLoadPackages: (String) -> Unit = {},
  onDeletePackage: (packageType: String, packageName: String) -> Unit = { _, _ -> },
  onLoadOrgRepos: (String) -> Unit = {},
  onClearAccessMessages: () -> Unit = {},
  onRefreshSettings: () -> Unit = {},
  onRefreshOfflineCache: () -> Unit = {},
  onDeleteRepoOfflineCache: (String) -> Unit = {},
  onClearOfflineContentCache: () -> Unit = {},
  onClearDiskTempAndApkCache: () -> Unit = {},
  onResetAllCache: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showSetupGuide by remember { mutableStateOf(false) }
  var showAccountSheet by remember { mutableStateOf(false) }
  var showCustomColorDialog by remember { mutableStateOf(false) }
  var tokenTargetAccount by remember { mutableStateOf<SavedAccount?>(null) }
  var isUpdatingToken by remember { mutableStateOf(false) }
  var updateTokenError by remember { mutableStateOf<String?>(null) }
  var showAccessCenter by remember { mutableStateOf(false) }
  var accessCenterOrgFilter by remember { mutableStateOf<String?>(null) }
  var showCachedRepoBreakdown by remember { mutableStateOf(false) }
  var showResetAllCacheDialog by remember { mutableStateOf(false) }
  var isPullRefreshing by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    onRefreshOfflineCache()
  }

  LaunchedEffect(isPullRefreshing, state.isSyncing, state.ecosystem.isLoadingEcosystem) {
    if (isPullRefreshing && !state.isSyncing && !state.ecosystem.isLoadingEcosystem) {
      delay(250)
      isPullRefreshing = false
    }
  }

  fun openManageActiveToken() {
    val active = state.session.savedAccounts.firstOrNull {
      it.accountKey == state.session.activeAccountKey && it.authMode == AuthMode.TOKEN
    } ?: state.session.savedAccounts.firstOrNull {
      it.authMode == AuthMode.TOKEN && it.token.isNotBlank()
    } ?: if (state.session.token.isNotBlank()) {
      SavedAccount(
        accountKey = state.session.activeAccountKey,
        authMode = AuthMode.TOKEN,
        token = state.session.token,
        userLogin = state.session.userLogin,
        userName = state.session.userName,
        userAvatarUrl = state.session.userAvatarUrl,
        oauthScopes = state.session.oauthScopes,
      )
    } else null
    if (active != null) {
      updateTokenError = null
      tokenTargetAccount = active
    } else {
      onAddAccount()
    }
  }

  PullToRefreshBox(
    isRefreshing = isPullRefreshing,
    onRefresh = {
      isPullRefreshing = true
      onRefreshSettings()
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
    item(key = "ios_profile_header") {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp),
      ) {
        if (state.session.userAvatarUrl.isNotBlank()) {
          AsyncImage(
            model = state.session.userAvatarUrl,
            contentDescription = "Profile avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(76.dp)
              .clip(CircleShape)
              .border(3.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
          )
        } else {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(76.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = state.session.userLogin.take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
        Text(
          text = state.session.userName.ifBlank { state.session.userLogin },
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "@${state.session.userLogin} • ${state.repos.size} projects",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )

        if (state.ecosystem.orgs.isNotEmpty()) {
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
          ) {
            state.ecosystem.orgs.forEach { org ->
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                  .clip(RoundedCornerShape(50))
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                  .clickable {
                    accessCenterOrgFilter = org.login
                    showAccessCenter = true
                  },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                ) {
                  if (!org.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                      model = org.avatarUrl,
                      contentDescription = org.login,
                      modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                  }
                  Text(
                    text = org.login,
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

    item(key = "ios_monthly_activity_tracker") {
      MonthlyContributionTracker(
        events = state.ecosystem.userEvents,
        repos = state.repos,
        syncActivities = state.syncActivities,
      )
    }

    item(key = "obsidian_insight_banner") {
      val quotaText = if (state.ecosystem.rateLimitRemaining != null && state.ecosystem.rateLimitLimit != null) {
        "API Quota: ${state.ecosystem.rateLimitRemaining}/${state.ecosystem.rateLimitLimit} remaining"
      } else {
        "Live ETag polling active • Zero wasted quota"
      }
      val scopeText = state.session.oauthScopes.ifBlank { "Public read access" }

      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .clickable {
            accessCenterOrgFilter = null
            showAccessCenter = true
          },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(16.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = quotaText,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.inverseOnSurface,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Scopes: $scopeText",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.85f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    item(key = "token_api_vault") {
      TokenApiVaultCard(
        activeToken = state.session.token,
        activeLogin = state.session.userLogin,
        activeAccountKey = state.session.activeAccountKey,
        oauthScopes = state.session.oauthScopes,
        savedTokenAccounts = state.session.savedAccounts,
        onCopySuccess = onShowMessage,
        onRequestChangeToken = { target ->
          updateTokenError = null
          tokenTargetAccount = target
        },
        onOpenAccessCenter = {
          accessCenterOrgFilter = null
          showAccessCenter = true
        },
      )
    }

    item(key = "ios_grouped_actions") {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
      ) {
        Column {
          IosGroupedRow(
            icon = Icons.Rounded.AdminPanelSettings,
            title = "Full Access & Security Center",
            subtitle = "SSH/GPG keys, Codespaces, Packages & Scopes",
            onClick = {
              accessCenterOrgFilter = null
              showAccessCenter = true
            },
            modifier = Modifier.testTag("settings_access_center_row"),
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(1.dp)
              .padding(horizontal = 16.dp)
              .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
          )
          IosGroupedRow(
            icon = Icons.Rounded.Group,
            title = "GitHub Accounts",
            subtitle = "Switch, view API tokens or add accounts",
            trailingBadge = "${state.session.savedAccounts.size}",
            onClick = { showAccountSheet = true },
            modifier = Modifier.testTag("settings_accounts_grouped_row"),
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(1.dp)
              .padding(horizontal = 16.dp)
              .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
          )
          IosGroupedRow(
            icon = Icons.Rounded.HelpOutline,
            title = "Visual Setup Guide",
            subtitle = "4-step walkthrough for tokens & multi-account",
            onClick = { showSetupGuide = true },
            modifier = Modifier.testTag("settings_visual_guide_button"),
          )
        }
      }
    }

    item(key = "account_card") {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Text("Connected Profiles", style = MaterialTheme.typography.titleMedium)

          state.session.savedAccounts.forEach { account ->
            val isActive = account.accountKey == state.session.activeAccountKey
            SavedAccountRow(
              account = account,
              isActive = isActive,
              onSelect = { if (!isActive) onSwitchAccount(account.accountKey) },
              onManageToken = if (account.authMode == AuthMode.TOKEN) {
                {
                  updateTokenError = null
                  tokenTargetAccount = account
                }
              } else null,
              onRemove = { onRemoveAccount(account.accountKey) },
            )
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Button(
              onClick = onAddAccount,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("settings_add_account_button"),
            ) {
              Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Add Account")
            }
            OutlinedButton(
              onClick = onSignOut,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .height(48.dp)
                .testTag("sign_out_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sign Out")
            }
          }
        }
      }
    }

    item(key = "appearance_card") {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Theme & Color Studio", style = MaterialTheme.typography.titleMedium)
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            listOf(
              Triple(ThemePreference.SYSTEM, "System", Icons.Rounded.SettingsBrightness),
              Triple(ThemePreference.LIGHT, "Light", Icons.Rounded.LightMode),
              Triple(ThemePreference.DARK, "Dark", Icons.Rounded.DarkMode),
            ).forEach { (pref, label, icon) ->
              FilterChip(
                selected = state.session.themePreference == pref,
                onClick = { onThemeChange(pref) },
                shape = RoundedCornerShape(50),
                label = { Text(label, maxLines = 1) },
                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("theme_chip_${pref.name.lowercase()}"),
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Accent Color Palette", style = MaterialTheme.typography.titleSmall)
              TextButton(
                onClick = { showCustomColorDialog = true },
                modifier = Modifier.testTag("open_custom_theme_picker_button"),
              ) {
                Text("Custom Hex / Sliders")
              }
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            ) {
              ThemeColorPresets.forEach { preset ->
                val isSelected = !state.session.useDynamicColor &&
                  (state.session.themeSeedColorArgb and 0xFFFFFF) == (preset.colorArgb and 0xFFFFFF)
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(preset.colorArgb))
                    .border(
                      width = if (isSelected) 3.dp else 1.dp,
                      color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                      shape = CircleShape,
                    )
                    .clickable {
                      if (state.session.useDynamicColor) onDynamicColorChange(false)
                      onThemeSeedColorChange(preset.colorArgb)
                    },
                ) {
                  if (isSelected) {
                    Box(
                      modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    )
                  }
                }
              }

              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                  .size(36.dp)
                  .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                  .clickable { showCustomColorDialog = true },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = "Pick custom color",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Wallpaper Dynamic Color", style = MaterialTheme.typography.titleSmall)
                Text(
                  text = "Turn off to use your selected Theme Color Studio palette",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = state.session.useDynamicColor,
                onCheckedChange = onDynamicColorChange,
                modifier = Modifier.testTag("dynamic_color_switch"),
              )
            }
          }
        }
      }
    }

    item(key = "sync_interval_card") {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Real-Time Sync Frequency", style = MaterialTheme.typography.titleMedium)
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(15 to "15s Live", 30 to "30s", 60 to "60s", 0 to "Manual").forEach { (sec, label) ->
              FilterChip(
                selected = state.session.syncIntervalSeconds == sec,
                onClick = { onSyncIntervalChange(sec) },
                shape = RoundedCornerShape(50),
                label = { Text(label) },
                modifier = Modifier.testTag("sync_interval_$sec"),
              )
            }
          }
        }
      }
    }

    item(key = "delete_mode_card") {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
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
              Icon(
                imageVector = Icons.Rounded.DeleteSweep,
                contentDescription = null,
                tint = if (state.session.directDeleteEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("Delete Confirmation Mode", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = if (state.session.directDeleteEnabled) {
                    "Quick Confirm: 1-tap confirmation dialog before deleting"
                  } else {
                    "Safe Confirm: Requires typing repo name inside confirmation dialog"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
              checked = state.session.directDeleteEnabled,
              onCheckedChange = onDirectDeleteChange,
              modifier = Modifier.testTag("direct_delete_switch"),
            )
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            FilterChip(
              selected = !state.session.directDeleteEnabled,
              onClick = { onDirectDeleteChange(false) },
              shape = RoundedCornerShape(50),
              label = { Text("Safe (Type Name)") },
              modifier = Modifier
                .weight(1f)
                .testTag("non_direct_delete_chip"),
            )
            FilterChip(
              selected = state.session.directDeleteEnabled,
              onClick = { onDirectDeleteChange(true) },
              shape = RoundedCornerShape(50),
              label = { Text("Quick Confirm") },
              modifier = Modifier
                .weight(1f)
                .testTag("direct_delete_chip"),
            )
          }
        }
      }
    }

    item(key = "offline_cache_storage_card") {
      val summary = state.offlineCacheSummary
      val hasOfflineContent = summary.offlineRepoCount > 0 || summary.cachedFilesCount > 0 || summary.cachedGistsCount > 0
      val hasAnyCache = summary.totalBytes > 0L || summary.cachedRepoListCount > 0 || summary.syncLogCount > 0

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
          .testTag("offline_cache_storage_card"),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Rounded.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("Offline Cache & Storage", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "${summary.explicitlySavedCount} saved offline • ${summary.cachedFilesCount} files cached",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.testTag("offline_cache_total_badge"),
              ) {
                Text(
                  text = ApkInstallerHelper.formatBytes(summary.totalBytes),
                  style = MaterialTheme.typography.labelLarge,
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
              IconButton(
                onClick = onRefreshOfflineCache,
                modifier = Modifier.testTag("refresh_cache_stats_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Recalculate offline cache storage",
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(12.dp),
            ) {
              CacheStorageBreakdownRow(
                label = "Offline Repos & Details",
                detail = "${summary.offlineRepoCount} repos (${summary.explicitlySavedCount} saved)",
                sizeBytes = summary.repoDetailsBytes,
              )
              CacheStorageBreakdownRow(
                label = "Cached Source Files",
                detail = "${summary.cachedFilesCount} files",
                sizeBytes = summary.cachedFilesBytes,
              )
              CacheStorageBreakdownRow(
                label = "Gists & Repo Catalog",
                detail = "${summary.cachedGistsCount} gists • ${summary.cachedRepoListCount} repos",
                sizeBytes = summary.cachedGistsBytes + summary.repoListBytes,
              )
              CacheStorageBreakdownRow(
                label = "APKs, ZIPs & Temp Cache",
                detail = if (summary.apkCacheBytes > 0L) {
                  "Includes ${ApkInstallerHelper.formatBytes(summary.apkCacheBytes)} APKs"
                } else {
                  "Disk cache & downloads"
                },
                sizeBytes = summary.diskTempAndApkBytes,
              )
            }
          }

          if (summary.cachedRepos.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { showCachedRepoBreakdown = !showCachedRepoBreakdown }
                .testTag("toggle_cached_repos_breakdown"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Text(
                  text = "Cached Repositories (${summary.cachedRepos.size})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Icon(
                  imageVector = if (showCachedRepoBreakdown) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = if (showCachedRepoBreakdown) "Collapse cached repositories" else "Expand cached repositories",
                )
              }
            }

            AnimatedVisibility(visible = showCachedRepoBreakdown) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.cachedRepos.forEach { item ->
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                      .fillMaxWidth()
                      .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Text(
                            text = item.fullName,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                          )
                          if (item.explicitlySavedOffline) {
                            Surface(
                              shape = RoundedCornerShape(6.dp),
                              color = SyncActiveColor.copy(alpha = 0.16f),
                            ) {
                              Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                              ) {
                                Icon(
                                  imageVector = Icons.Rounded.CloudDone,
                                  contentDescription = null,
                                  tint = SyncActiveColor,
                                  modifier = Modifier.size(11.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                  text = "Saved",
                                  style = MaterialTheme.typography.labelSmall,
                                  color = SyncActiveColor,
                                )
                              }
                            }
                          }
                        }
                        Text(
                          text = "${item.cachedFilesCount} files • ${ApkInstallerHelper.formatBytes(item.totalBytes)}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      IconButton(
                        onClick = { onDeleteRepoOfflineCache(item.fullName) },
                        modifier = Modifier.testTag("delete_repo_cache_${item.fullName}"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.DeleteOutline,
                          contentDescription = "Delete offline cache for ${item.fullName}",
                          tint = MaterialTheme.colorScheme.error,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            FilledTonalButton(
              onClick = onClearOfflineContentCache,
              enabled = hasOfflineContent,
              shape = RoundedCornerShape(50),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("clear_offline_cache_button"),
            ) {
              Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Clear Offline", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (summary.diskTempAndApkBytes > 0L) {
              OutlinedButton(
                onClick = onClearDiskTempAndApkCache,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("clear_temp_cache_button"),
              ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear APKs", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }

          OutlinedButton(
            onClick = { showResetAllCacheDialog = true },
            enabled = hasAnyCache,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("reset_all_cache_button"),
          ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reset All App Cache")
          }
        }
      }
    }

    item(key = "error_diagnostics_card") {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              imageVector = Icons.Rounded.BugReport,
              contentDescription = null,
              tint = if (errorLogsCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("Error & Crash Inspector", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (errorLogsCount > 0) {
                  "$errorLogsCount captured error${if (errorLogsCount == 1) "" else "s"} — tap to copy & paste"
                } else {
                  "Automatic error & crash capture active (0 errors)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Spacer(modifier = Modifier.width(8.dp))
          FilledTonalButton(
            onClick = {
              if (errorLogsCount > 0) {
                onOpenErrorLogs()
              } else {
                onShowMessage("No errors or crashes captured yet.")
              }
            },
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag("open_error_inspector_button"),
          ) {
            Text(if (errorLogsCount > 0) "Inspect ($errorLogsCount)" else "Logs")
          }
        }
      }
    }

    item(key = "startup_launch_card") {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              imageVector = Icons.Rounded.Home,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text("Direct Home on Launch", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (state.session.directHomeOnLaunch) {
                  "When API/Token is added, app opens directly on Home page"
                } else {
                  "Show API setup screen on startup even when API is saved"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = state.session.directHomeOnLaunch,
            onCheckedChange = onDirectHomeOnLaunchChange,
            modifier = Modifier.testTag("direct_home_launch_switch"),
          )
        }
      }
    }

    item(key = "widget_studio_card") {
      val pinnedEntities = state.session.pinnedRepos.mapNotNull { fullName ->
        state.repos.firstOrNull { it.fullName == fullName }
      }.ifEmpty { state.repos.take(3) }

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(16.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Home Screen Widget Studio", style = MaterialTheme.typography.titleMedium)
          }

          Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 2.dp,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "@${state.session.userLogin}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Sync • + Repo • ZIP",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              pinnedEntities.take(3).forEach { repo ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onOpenRepo(repo.ownerLogin, repo.name) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                  Text(
                    text = repo.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Text(
                    text = "${repo.language.ifBlank { repo.defaultBranch }} • ★${repo.starsCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }

          if (state.repos.isNotEmpty()) {
            Text(
              text = "Pin up to 4 repos for instant widget access:",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              state.repos.take(10).forEach { repo ->
                val isPinned = repo.fullName in state.session.pinnedRepos
                FilterChip(
                  selected = isPinned,
                  onClick = { onTogglePinWidgetRepo(repo.fullName) },
                  shape = RoundedCornerShape(50),
                  label = { Text(repo.name, maxLines = 1) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.PushPin,
                      contentDescription = null,
                      modifier = Modifier.size(14.dp),
                    )
                  },
                )
              }
            }
          }

          Button(
            onClick = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = AppWidgetManager.getInstance(context)
                val provider = ComponentName(context, RepoPulseWidgetReceiver::class.java)
                if (manager.isRequestPinAppWidgetSupported) {
                  manager.requestPinAppWidget(provider, null, null)
                } else {
                  onShowMessage("Long-press your home screen and select Widgets -> GitHub Pro.")
                }
              } else {
                onShowMessage("Long-press your home screen and select Widgets -> GitHub Pro.")
              }
            },
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("add_widget_button"),
          ) {
            Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Widget to Home Screen")
          }
        }
      }
    }
  }
  }

  if (showResetAllCacheDialog) {
    AlertDialog(
      onDismissRequest = { showResetAllCacheDialog = false },
      title = { Text("Reset All App Cache?") },
      text = {
        Text(
          "This will delete all offline saved repositories, cached source files, gists, repository list cache, sync logs, and downloaded APKs/temp files (${ApkInstallerHelper.formatBytes(state.offlineCacheSummary.totalBytes)}). Your signed-in GitHub accounts and settings will stay intact.",
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showResetAllCacheDialog = false
            onResetAllCache()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
          modifier = Modifier.testTag("confirm_reset_all_cache_button"),
        ) {
          Text("Reset Cache")
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetAllCacheDialog = false }) {
          Text("Cancel")
        }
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

  if (showSetupGuide) {
    SetupGuideModal(
      onDismiss = { showSetupGuide = false },
      onTryTokenTab = {
        showSetupGuide = false
        onAddAccount()
      },
    )
  }

  if (showCustomColorDialog) {
    CustomThemeColorDialog(
      currentSeedArgb = state.session.themeSeedColorArgb,
      onDismiss = { showCustomColorDialog = false },
      onApplyColor = { argb ->
        showCustomColorDialog = false
        if (state.session.useDynamicColor) onDynamicColorChange(false)
        onThemeSeedColorChange(argb)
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

  if (showAccessCenter) {
    AccessCenterDialog(
      oauthScopes = state.session.oauthScopes,
      orgs = state.ecosystem.orgs,
      isTokenAuth = state.session.authMode == AuthMode.TOKEN,
      accessState = accessState,
      initialOrgFilter = accessCenterOrgFilter,
      onLoadData = onLoadAccessData,
      onChangeTokenClick = { openManageActiveToken() },
      onAddSshKey = onAddSshKey,
      onDeleteSshKey = onDeleteSshKey,
      onAddSshSigningKey = onAddSshSigningKey,
      onDeleteSshSigningKey = onDeleteSshSigningKey,
      onDeleteGpgKey = onDeleteGpgKey,
      onStartCodespace = onStartCodespace,
      onStopCodespace = onStopCodespace,
      onLoadPackages = onLoadPackages,
      onDeletePackage = onDeletePackage,
      onLoadOrgRepos = onLoadOrgRepos,
      onOpenRepo = onOpenRepo,
      onClearMessages = onClearAccessMessages,
      onDismiss = { showAccessCenter = false },
    )
  }
}

@Composable
private fun CacheStorageBreakdownRow(
  label: String,
  detail: String,
  sizeBytes: Long,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
      )
      Text(
        text = detail,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Text(
      text = ApkInstallerHelper.formatBytes(sizeBytes),
      style = MaterialTheme.typography.labelMedium,
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.primary,
    )
  }
}
