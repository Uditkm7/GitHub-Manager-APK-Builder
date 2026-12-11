package com.jhdev.github.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.jhdev.github.R
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.SavedAccount
import com.jhdev.github.ui.components.ChangeTokenDialog
import com.jhdev.github.ui.components.InlineVisualSetupRoadmap
import com.jhdev.github.ui.components.SetupGuideModal
import com.jhdev.github.ui.components.TokenAccountItemRow
import com.jhdev.github.ui.state.OAuthDevicePrompt
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.util.ErrorDiagnosticEntry
import com.jhdev.github.util.ErrorDiagnosticsBus
import com.jhdev.github.util.GitHubScopeCatalog
import kotlinx.coroutines.launch

private enum class AuthTab(val label: String) {
  TOKEN("Access Token"),
  OAUTH("OAuth Device"),
  EXPLORER("Public User"),
}

@Composable
fun AuthScreen(
  isLoading: Boolean,
  isAddingAnotherAccount: Boolean = false,
  activeAccountHandle: String? = null,
  oauthPrompt: OAuthDevicePrompt?,
  errorMessage: String?,
  onSignInWithToken: (String) -> Unit,
  onStartOAuthDevice: (String) -> Unit,
  onCancelOAuthDevice: () -> Unit,
  onExplorePublicUser: (String) -> Unit,
  onOpenRepoByLink: () -> Unit = {},
  onCancelAddAccount: () -> Unit = {},
  savedTokenAccounts: List<SavedAccount> = emptyList(),
  onUpdateAccountToken: (accountKey: String?, newToken: String, onDone: (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> },
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  LaunchedEffect(errorMessage) {
    if (!errorMessage.isNullOrBlank()) {
      ErrorDiagnosticsBus.record(
        source = "Authentication / Setup",
        summary = errorMessage,
        details = errorMessage,
      )
    }
  }
  val scope = rememberCoroutineScope()
  val pagerState = rememberPagerState(initialPage = AuthTab.TOKEN.ordinal) { AuthTab.entries.size }
  val selectedTab = AuthTab.entries[pagerState.currentPage]
  var tokenInput by remember { mutableStateOf("") }
  var showToken by remember { mutableStateOf(false) }
  var oauthClientId by remember { mutableStateOf("") }
  var publicUsername by remember { mutableStateOf("") }
  var showSetupGuide by remember { mutableStateOf(false) }
  var manageTokenTarget by remember { mutableStateOf<SavedAccount?>(null) }
  var isUpdatingToken by remember { mutableStateOf(false) }
  var updateTokenError by remember { mutableStateOf<String?>(null) }

  val tokenAccounts = remember(savedTokenAccounts) {
    savedTokenAccounts.filter { it.authMode == AuthMode.TOKEN && it.token.isNotBlank() }
  }

  if (isAddingAnotherAccount) {
    BackHandler { onCancelAddAccount() }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainerLow,
          )
        )
      )
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
      if (isAddingAnotherAccount) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(
              onClick = onCancelAddAccount,
              modifier = Modifier.testTag("cancel_add_account_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to active account")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (!activeAccountHandle.isNullOrBlank()) "API & Account Setup" else "Add Another GitHub Account",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          if (!activeAccountHandle.isNullOrBlank()) {
            TextButton(
              onClick = onCancelAddAccount,
              modifier = Modifier.testTag("continue_to_home_button"),
            ) {
              Text("Open Home (@$activeAccountHandle)")
            }
          }
        }
      } else {
        Spacer(modifier = Modifier.height(8.dp))
      }

      ElevatedCard(
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box {
          Image(
            painter = painterResource(id = R.drawable.img_hero_sync_1796898727539),
            contentDescription = "GitHub Pro Sync Illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(176.dp),
          )
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(14.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "GitHub Pro",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      Text(
        text = "Your GitHub Studio on Mobile",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "View, edit, commit, delete, import & export repositories with real-time sync and home screen widgets.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        AuthTab.entries.forEach { tab ->
          FilterChip(
            selected = selectedTab == tab,
            onClick = { scope.launch { pagerState.animateScrollToPage(tab.ordinal) } },
            label = { Text(tab.label, maxLines = 1) },
            leadingIcon = {
              Icon(
                imageVector = when (tab) {
                  AuthTab.TOKEN -> Icons.Rounded.Key
                  AuthTab.OAUTH -> Icons.Rounded.Devices
                  AuthTab.EXPLORER -> Icons.Rounded.PersonSearch
                },
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            modifier = Modifier.weight(1f),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
      ) {
        HorizontalPager(
          state = pagerState,
          verticalAlignment = Alignment.Top,
          modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("auth_tabs_pager"),
        ) { pageIdx ->
          val tab = AuthTab.entries[pageIdx]
          Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp),
          ) {
            when (tab) {
              AuthTab.TOKEN -> {
                Text(
                  text = "Connect with GitHub Token",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "All 21 full-access scopes enabled: repos, workflows, packages, orgs, keys, hooks, codespaces, gists, notifications, copilot & projects.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                  value = tokenInput,
                  onValueChange = { tokenInput = it },
                  label = { Text("Personal Access Token (ghp_... / github_pat_...)") },
                  singleLine = true,
                  visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                  trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                      Icon(
                        imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showToken) "Hide token" else "Show token",
                      )
                    }
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pat_token_input"),
                )

                Button(
                  onClick = { onSignInWithToken(tokenInput) },
                  enabled = !isLoading && tokenInput.isNotBlank(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pat_sign_in_button"),
                ) {
                  if (isLoading) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  } else {
                    Text("Authenticate & Sync")
                  }
                }

                OutlinedButton(
                  onClick = {
                    runCatching {
                      context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL)),
                      )
                    }
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_full_access_token_button"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Generate Full-Access Token on GitHub")
                }

                if (tokenAccounts.isNotEmpty()) {
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = "Connected API Tokens (View • Copy • Change)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  tokenAccounts.forEach { account ->
                    val isActive = !activeAccountHandle.isNullOrBlank() &&
                      account.userLogin.equals(activeAccountHandle, ignoreCase = true)
                    TokenAccountItemRow(
                      account = account,
                      isActive = isActive,
                      onCopy = {
                        clipboardManager.setText(AnnotatedString(account.token))
                        onShowMessage("Copied API token for @${account.userLogin}")
                      },
                      onChange = {
                        updateTokenError = null
                        manageTokenTarget = account
                      },
                    )
                  }
                }
              }

              AuthTab.OAUTH -> {
                Text(
                  text = "GitHub OAuth Device Flow",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Have a GitHub OAuth App Client ID with Device Flow enabled? Authenticate in your browser without pasting tokens.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (oauthPrompt == null) {
                  OutlinedTextField(
                    value = oauthClientId,
                    onValueChange = { oauthClientId = it },
                    label = { Text("GitHub OAuth Client ID") },
                    placeholder = { Text("Ov23li...") },
                    singleLine = true,
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("oauth_client_id_input"),
                  )
                  Button(
                    onClick = { onStartOAuthDevice(oauthClientId) },
                    enabled = !isLoading && oauthClientId.isNotBlank(),
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(50.dp)
                      .testTag("start_oauth_device_button"),
                  ) {
                    Text("Request Device Code")
                  }
                } else {
                  Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      modifier = Modifier.padding(16.dp),
                    ) {
                      Text(
                        text = "Enter this code on GitHub:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                      )
                      Spacer(modifier = Modifier.height(6.dp))
                      Text(
                        text = oauthPrompt.userCode,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Spacer(modifier = Modifier.height(10.dp))
                      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                          onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(oauthPrompt.verificationUri)))
                          },
                        ) {
                          Text("Open GitHub")
                        }
                        TextButton(onClick = onCancelOAuthDevice) {
                          Text("Cancel")
                        }
                      }
                      Spacer(modifier = Modifier.height(6.dp))
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Waiting for authorization...", style = MaterialTheme.typography.bodySmall)
                      }
                    }
                  }
                }
              }

              AuthTab.EXPLORER -> {
                Text(
                  text = "Explore Public Repositories",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Browse, inspect files, view commits, and export ZIP archives for any public GitHub profile (read-only).",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                  value = publicUsername,
                  onValueChange = { publicUsername = it },
                  label = { Text("GitHub Username") },
                  placeholder = { Text("torvalds") },
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("public_username_input"),
                )
                Button(
                  onClick = { onExplorePublicUser(publicUsername) },
                  enabled = !isLoading && publicUsername.isNotBlank(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("explore_public_button"),
                ) {
                  if (isLoading) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  } else {
                    Text("Explore Public Projects")
                  }
                }
              }
            }
          }
        }
      }

      AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
        val errText = errorMessage.orEmpty()
        var copiedAuthErr by remember(errText) { mutableStateOf(false) }
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(MaterialTheme.shapes.medium),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Text(
              text = errText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = {
                val report = ErrorDiagnosticsBus.formatReport(
                  ErrorDiagnosticEntry(
                    source = "Authentication / Setup",
                    summary = errText,
                    details = errText,
                  ),
                )
                clipboardManager.setText(AnnotatedString(report))
                copiedAuthErr = true
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
              modifier = Modifier.testTag("copy_auth_error_button"),
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(if (copiedAuthErr) "Copied" else "Copy", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      OutlinedButton(
        onClick = onOpenRepoByLink,
        shape = RoundedCornerShape(50),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("auth_open_repo_by_link_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Link,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Open Any Repo by Link (No Sign-in)")
      }

      Spacer(modifier = Modifier.height(14.dp))

      InlineVisualSetupRoadmap(
        onOpenFullGuide = { showSetupGuide = true },
      )

      Spacer(modifier = Modifier.height(24.dp))
    }
  }

  if (showSetupGuide) {
    SetupGuideModal(
      onDismiss = { showSetupGuide = false },
      onTryTokenTab = { scope.launch { pagerState.animateScrollToPage(AuthTab.TOKEN.ordinal) } },
    )
  }

  manageTokenTarget?.let { target ->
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
            manageTokenTarget = null
          } else {
            updateTokenError = err ?: "Could not verify new token"
          }
        }
      },
      onDismiss = { if (!isUpdatingToken) manageTokenTarget = null },
    )
  }
}
