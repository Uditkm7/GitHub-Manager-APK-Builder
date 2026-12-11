package com.jhdev.github.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.SavedAccount
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.util.GitHubScopeCatalog

@Composable
fun TokenApiVaultCard(
  activeToken: String,
  activeLogin: String,
  activeAccountKey: String,
  oauthScopes: String,
  savedTokenAccounts: List<SavedAccount>,
  onCopySuccess: (String) -> Unit,
  onRequestChangeToken: (SavedAccount) -> Unit,
  onOpenAccessCenter: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  val accountsToShow = remember(savedTokenAccounts, activeToken, activeLogin, activeAccountKey, oauthScopes) {
    val cleanList = savedTokenAccounts.filter { it.authMode == AuthMode.TOKEN && it.token.isNotBlank() }
    if (cleanList.isNotEmpty()) {
      cleanList
    } else if (activeToken.isNotBlank()) {
      listOf(
        SavedAccount(
          accountKey = activeAccountKey.ifBlank { "${AuthMode.TOKEN.name}:$activeLogin" },
          authMode = AuthMode.TOKEN,
          token = activeToken,
          userLogin = activeLogin,
          oauthScopes = oauthScopes,
        ),
      )
    } else {
      emptyList()
    }
  }

  val grantedCount = remember(oauthScopes) {
    GitHubScopeCatalog.countGrantedCatalogScopes(oauthScopes)
  }
  val totalCatalog = GitHubScopeCatalog.FULL_ACCESS_SCOPES.size

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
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
          Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text("API Token & Access Vault", style = MaterialTheme.typography.titleMedium)
            Text(
              text = if (accountsToShow.isEmpty()) "No API token saved (read-only mode)"
              else "View, copy or replace connected GitHub tokens",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (accountsToShow.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(50),
            color = if (grantedCount >= totalCatalog) {
              SyncActiveColor.copy(alpha = 0.18f)
            } else {
              MaterialTheme.colorScheme.primaryContainer
            },
          ) {
            Text(
              text = "$grantedCount/$totalCatalog Scopes",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (grantedCount >= totalCatalog) SyncActiveColor else MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
          }
        }
      }

      if (accountsToShow.isNotEmpty()) {
        accountsToShow.forEach { account ->
          val isActive = account.accountKey == activeAccountKey || account.userLogin.equals(activeLogin, ignoreCase = true)
          TokenAccountItemRow(
            account = account,
            isActive = isActive,
            onCopy = {
              clipboardManager.setText(AnnotatedString(account.token))
              onCopySuccess("Copied API token for @${account.userLogin}")
            },
            onChange = { onRequestChangeToken(account) },
          )
        }
      }

      FilledTonalButton(
        onClick = onOpenAccessCenter,
        shape = RoundedCornerShape(50),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("open_access_center_button"),
      ) {
        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Full Access & Security Center")
      }
    }
  }
}

@Composable
fun TokenAccountItemRow(
  account: SavedAccount,
  isActive: Boolean,
  onCopy: () -> Unit,
  onChange: () -> Unit,
) {
  var revealed by remember(account.accountKey, account.token) { mutableStateOf(false) }
  var justCopied by remember(account.accountKey, account.token) { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (isActive) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = 1.dp,
        color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
        shape = RoundedCornerShape(16.dp),
      ),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = "@${account.userLogin}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = GitHubScopeCatalog.detectTokenTypeLabel(account.token),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
          if (isActive) {
            Surface(
              shape = RoundedCornerShape(50),
              color = SyncActiveColor.copy(alpha = 0.16f),
            ) {
              Text(
                text = "Active",
                style = MaterialTheme.typography.labelSmall,
                color = SyncActiveColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
        }
        IconButton(
          onClick = { revealed = !revealed },
          modifier = Modifier
            .size(36.dp)
            .testTag("toggle_reveal_token_${account.userLogin}"),
        ) {
          Icon(
            imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = if (revealed) "Hide token" else "Reveal token",
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(10.dp))
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        if (revealed) {
          SelectionContainer {
            Text(
              text = account.token,
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("revealed_token_text_${account.userLogin}"),
            )
          }
        } else {
          Text(
            text = GitHubScopeCatalog.maskToken(account.token),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = {
            onCopy()
            justCopied = true
          },
          shape = RoundedCornerShape(50),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .height(40.dp)
            .testTag("copy_token_button_${account.userLogin}"),
        ) {
          Icon(
            imageVector = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(if (justCopied) "Copied" else "Copy API", maxLines = 1)
        }
        Button(
          onClick = onChange,
          shape = RoundedCornerShape(50),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .height(40.dp)
            .testTag("change_token_button_${account.userLogin}"),
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(modifier = Modifier.width(5.dp))
          Text("Change API", maxLines = 1)
        }
      }
    }
  }
}

@Composable
fun ChangeTokenDialog(
  targetAccount: SavedAccount,
  isSaving: Boolean,
  errorMessage: String?,
  onConfirmChange: (newToken: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  var newToken by remember(targetAccount.accountKey) { mutableStateOf("") }
  var showCurrent by remember { mutableStateOf(false) }
  var showNew by remember { mutableStateOf(true) }
  var copiedOld by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = {
      Text("Manage API Token (@${targetAccount.userLogin})", fontWeight = FontWeight.Bold)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (targetAccount.token.isNotBlank()) {
          Text(
            text = "Current Connected Token",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
              SelectionContainer(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (showCurrent) targetAccount.token else GitHubScopeCatalog.maskToken(targetAccount.token),
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                )
              }
              IconButton(onClick = { showCurrent = !showCurrent }, modifier = Modifier.size(32.dp)) {
                Icon(
                  imageVector = if (showCurrent) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = if (showCurrent) "Hide current token" else "Show current token",
                  modifier = Modifier.size(16.dp),
                )
              }
              IconButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(targetAccount.token))
                  copiedOld = true
                },
                modifier = Modifier.size(32.dp),
              ) {
                Icon(
                  imageVector = if (copiedOld) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                  contentDescription = "Copy current token",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = newToken,
          onValueChange = { newToken = it },
          label = { Text("New GitHub API Token") },
          placeholder = { Text("ghp_... or github_pat_...") },
          singleLine = true,
          visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = {
                  val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                  if (clip.isNotEmpty()) newToken = clip
                },
              ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste token", modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { showNew = !showNew }) {
                Icon(
                  imageVector = if (showNew) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = if (showNew) "Hide new token" else "Show new token",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("change_token_input"),
        )

        OutlinedButton(
          onClick = {
            runCatching {
              context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL)),
              )
            }
          },
          shape = RoundedCornerShape(50),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Generate Full-Access Token on GitHub")
        }

        if (!errorMessage.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirmChange(newToken) },
        enabled = !isSaving && newToken.isNotBlank(),
        modifier = Modifier.testTag("confirm_change_token_button"),
      ) {
        if (isSaving) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
          Text("Verify & Update")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) {
        Text("Cancel")
      }
    },
  )
}
