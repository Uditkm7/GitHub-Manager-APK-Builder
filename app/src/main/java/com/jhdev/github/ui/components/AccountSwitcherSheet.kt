package com.jhdev.github.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.SavedAccount
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherSheet(
  accounts: List<SavedAccount>,
  activeAccountKey: String,
  onDismiss: () -> Unit,
  onSwitchAccount: (String) -> Unit,
  onRemoveAccount: (String) -> Unit,
  onAddAccount: () -> Unit,
  onOpenSetupGuide: () -> Unit,
  onManageAccountToken: ((SavedAccount) -> Unit)? = null,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp)
        .padding(bottom = 24.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Text("GitHub Accounts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            text = "${accounts.size} account(s) saved • Tap any to switch",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = {
          onDismiss()
          onOpenSetupGuide()
        }) {
          Icon(Icons.Rounded.HelpOutline, contentDescription = "Setup guide", tint = MaterialTheme.colorScheme.primary)
        }
      }

      accounts.forEach { account ->
        val isActive = account.accountKey == activeAccountKey
        SavedAccountRow(
          account = account,
          isActive = isActive,
          onSelect = {
            if (!isActive) {
              onSwitchAccount(account.accountKey)
            }
            onDismiss()
          },
          onManageToken = if (account.authMode == AuthMode.TOKEN && onManageAccountToken != null) {
            {
              onDismiss()
              onManageAccountToken(account)
            }
          } else null,
          onRemove = { onRemoveAccount(account.accountKey) },
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      Button(
        onClick = {
          onDismiss()
          onAddAccount()
        },
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("sheet_add_account_button"),
      ) {
        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add Another GitHub Account")
      }

      OutlinedButton(
        onClick = {
          onDismiss()
          onOpenSetupGuide()
        },
        modifier = Modifier
          .fillMaxWidth()
          .height(46.dp)
          .testTag("sheet_setup_guide_button"),
      ) {
        Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("View Step-by-Step Visual Guide")
      }
    }
  }
}

@Composable
fun SavedAccountRow(
  account: SavedAccount,
  isActive: Boolean,
  onSelect: () -> Unit,
  onRemove: () -> Unit,
  onManageToken: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    else MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .border(
        width = 1.dp,
        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        shape = MaterialTheme.shapes.medium,
      )
      .clickable(onClick = onSelect)
      .testTag("saved_account_${account.userLogin}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      if (account.userAvatarUrl.isNotBlank()) {
        AsyncImage(
          model = account.userAvatarUrl,
          contentDescription = "${account.userLogin} avatar",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape),
        )
      } else {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(account.userLogin.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
          }
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = account.userName.ifBlank { account.userLogin },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = if (account.authMode == AuthMode.TOKEN) "Token" else "Public",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = "@${account.userLogin}",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (isActive) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = "Active account",
          tint = SyncActiveColor,
          modifier = Modifier
            .padding(end = 4.dp)
            .size(20.dp),
        )
      }
      if (onManageToken != null && account.authMode == AuthMode.TOKEN) {
        IconButton(
          onClick = onManageToken,
          modifier = Modifier.testTag("manage_account_token_${account.userLogin}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Key,
            contentDescription = "View, copy or change API token for ${account.userLogin}",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp),
          )
        }
      }
      IconButton(onClick = onRemove) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = "Remove account ${account.userLogin}",
          tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}
