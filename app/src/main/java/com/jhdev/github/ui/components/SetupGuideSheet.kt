package com.jhdev.github.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.util.GitHubScopeCatalog

private data class GuideStepInfo(
  val number: Int,
  val title: String,
  val subtitle: String,
)

private val guideSteps = listOf(
  GuideStepInfo(1, "Pick Your Connection Mode", "Choose Token, OAuth Device, or Public Explorer"),
  GuideStepInfo(2, "Create Full-Access GitHub Token", "Auto-select all 21 scopes (repos, workflow, keys, packages, codespaces...)"),
  GuideStepInfo(3, "View, Copy, Change & Sync", "Manage your API token anytime in Settings or Setup"),
  GuideStepInfo(4, "Add & Switch Multiple Accounts", "Manage personal, work & client GitHub profiles"),
)

@Composable
fun InlineVisualSetupRoadmap(
  onOpenFullGuide: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier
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
        Column(modifier = Modifier.weight(1f)) {
          Text("Quick Setup Roadmap", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "4 visual steps to connect & add multiple accounts",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OutlinedButton(
          onClick = onOpenFullGuide,
          modifier = Modifier.testTag("open_visual_guide_button"),
        ) {
          Text("Visual Guide")
        }
      }

      guideSteps.forEachIndexed { idx, step ->
        Row(
          verticalAlignment = Alignment.Top,
          modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable { onOpenFullGuide() }
            .padding(vertical = 4.dp),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = step.number.toString(),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimary,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
            if (idx < guideSteps.lastIndex) {
              Box(
                modifier = Modifier
                  .width(2.dp)
                  .height(16.dp)
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
              )
            }
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(text = step.title, style = MaterialTheme.typography.titleSmall)
            Text(
              text = step.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupGuideModal(
  onDismiss: () -> Unit,
  onTryTokenTab: () -> Unit,
) {
  val context = LocalContext.current
  var currentStep by remember { mutableIntStateOf(0) }
  val totalSteps = guideSteps.size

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
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_setup_guide_button")) {
              Icon(Icons.Rounded.Close, contentDescription = "Close setup guide")
            }
          },
          title = {
            Column {
              Text("Step-by-Step Setup Guide", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Step ${currentStep + 1} of $totalSteps",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          },
        )
      },
      bottomBar = {
        Surface(
          tonalElevation = 0.dp,
          color = MaterialTheme.colorScheme.background,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 16.dp),
          ) {
            if (currentStep > 0) {
              OutlinedButton(
                onClick = { currentStep -= 1 },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .height(48.dp)
                  .testTag("guide_prev_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Back")
              }
            } else {
              OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .height(48.dp)
                  .testTag("guide_skip_button"),
              ) {
                Text("Skip")
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
              onClick = {
                if (currentStep < totalSteps - 1) {
                  currentStep += 1
                } else {
                  onDismiss()
                  onTryTokenTab()
                }
              },
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("guide_next_button"),
            ) {
              Text(if (currentStep < totalSteps - 1) "Next" else "Start Setup")
              Spacer(modifier = Modifier.width(6.dp))
              Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
          }
        }
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 12.dp),
      ) {
        // iPhone-style segmented top progress dashes
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          guideSteps.forEachIndexed { idx, _ ->
            val filled = idx <= currentStep
            Box(
              modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(
                  if (filled) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                )
                .clickable { currentStep = idx },
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Interactive step pills
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          guideSteps.forEachIndexed { idx, step ->
            val selected = idx == currentStep
            Surface(
              shape = RoundedCornerShape(50),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(50))
                .clickable { currentStep = idx },
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 8.dp),
              ) {
                Text(
                  text = "Step ${step.number}",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        AnimatedContent(
          targetState = currentStep,
          transitionSpec = {
            (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
              (slideOutHorizontally { -it / 4 } + fadeOut())
          },
          label = "guide_step_anim",
        ) { stepIndex ->
          when (stepIndex) {
            0 -> Step1ConnectionModesVisual()
            1 -> Step2GenerateTokenVisual(
              onOpenGitHubTokens = {
                val url = GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
              },
            )
            2 -> Step3SyncAndWidgetsVisual()
            else -> Step4MultiAccountVisual()
          }
        }
      }
    }
  }
}

@Composable
private fun Step1ConnectionModesVisual() {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("Step 1: Choose How to Sign In", style = MaterialTheme.typography.headlineSmall)
    Text(
      text = "GitHub Pro supports 3 authentication modes depending on what you want to do:",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    VisualOptionCard(
      icon = Icons.Rounded.Key,
      badge = "Recommended",
      title = "Personal Access Token (PAT)",
      detail = "Full access: View private & public repos, edit code, commit, create branches, delete repos, and import/export ZIPs.",
      highlighted = true,
    )
    VisualOptionCard(
      icon = Icons.Rounded.Devices,
      badge = "OAuth App",
      title = "OAuth Device Flow",
      detail = "Enter your GitHub OAuth Client ID, get an 8-character code, and approve directly in your browser.",
    )
    VisualOptionCard(
      icon = Icons.Rounded.PersonSearch,
      badge = "Read-Only",
      title = "Public Username Explorer",
      detail = "Enter any GitHub username (no token needed) to browse public projects, commits, READMEs, and export ZIPs.",
    )
  }
}

@Composable
private fun Step2GenerateTokenVisual(onOpenGitHubTokens: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("Step 2: Generate Full-Access Token", style = MaterialTheme.typography.headlineSmall)
    Text(
      text = "Tap the button below to open GitHub with all 21 full-access scopes pre-selected, or review key capabilities:",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // Visual mockup of GitHub's scope checklist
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
          Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Pre-Selected Full-Access Scopes", style = MaterialTheme.typography.titleSmall)
        }
        ScopePreviewRow("repo, delete_repo, workflow", "Repos, commits, branches, Actions APK builds & repo deletion")
        ScopePreviewRow("user, gist, notifications", "Profile, emails, live inbox alerts & cloud Gist studio")
        ScopePreviewRow("admin:org, admin:repo_hook, project", "Organizations, repo webhooks & project boards")
        ScopePreviewRow("admin:public_key, gpg_key, ssh_signing_key", "Manage SSH, GPG & commit-signing keys from mobile")
        ScopePreviewRow("codespace, write:packages, delete:packages", "Control cloud Codespaces & GitHub Packages")
        ScopePreviewRow("admin:enterprise, audit_log, copilot, write:discussion", "Full organization, enterprise, audit & Copilot access")

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Tip: Set Expiration to '90 days' or 'No expiration', then click 'Generate token' at the bottom of GitHub and copy the ghp_... string.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }

    Button(
      onClick = onOpenGitHubTokens,
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp),
    ) {
      Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text("Open GitHub Token Generator")
    }
  }
}

@Composable
private fun Step3SyncAndWidgetsVisual() {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("Step 3: Connect, Real-Time Sync & Widgets", style = MaterialTheme.typography.headlineSmall)
    Text(
      text = "Paste your token on the Access Token tab and tap 'Authenticate & Sync'. GitHub Pro will immediately:",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    VisualOptionCard(
      icon = Icons.Rounded.Sync,
      badge = "Live Sync",
      title = "Real-Time ETag Sync Engine",
      detail = "Polls GitHub every 15s/30s/60s using conditional ETag headers so your projects stay fresh without wasting API rate limit.",
      highlighted = true,
    )
    VisualOptionCard(
      icon = Icons.Rounded.Widgets,
      badge = "Quick Access",
      title = "Material You Home Screen Widget",
      detail = "Pin up to 4 favorite repos in Settings -> Widgets and tap 'Add Widget to Home Screen' for 1-tap access, sync, new repo, and ZIP import.",
    )
  }
}

@Composable
private fun Step4MultiAccountVisual() {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("Step 4: Add & Switch Multiple Accounts", style = MaterialTheme.typography.headlineSmall)
    Text(
      text = "Keep your Personal, Work, Organization, and Public Explorer accounts connected at the same time:",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // Visual mockup of multi-account switcher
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
        Text("Account Switcher Preview", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        MockAccountRow("@personal-dev", "Token • Active", true)
        MockAccountRow("@work-studio", "Token • 1-Tap Switch", false)
        MockAccountRow("@torvalds", "Public Explorer • Read-only", false)
      }
    }

    VisualOptionCard(
      icon = Icons.Rounded.GroupAdd,
      badge = "Anytime",
      title = "How to Add Another Account",
      detail = "1. Tap your profile avatar in the top-left of the Projects tab (or open Settings).\n2. Tap 'Add Another GitHub Account'.\n3. Sign in with a second token or username — switch anytime in 1 tap!",
      highlighted = true,
    )
  }
}

@Composable
private fun VisualOptionCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  badge: String,
  title: String,
  detail: String,
  highlighted: Boolean = false,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    else MaterialTheme.colorScheme.surfaceContainerLowest,
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = 1.dp,
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.outlineVariant,
        shape = MaterialTheme.shapes.large,
      ),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      modifier = Modifier.padding(14.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = badge,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun ScopePreviewRow(scopeName: String, explanation: String) {
  Row(verticalAlignment = Alignment.Top) {
    Icon(
      imageVector = Icons.Rounded.CheckBox,
      contentDescription = null,
      tint = SyncActiveColor,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Column {
      Text(
        text = scopeName,
        style = MaterialTheme.typography.labelLarge,
        fontFamily = JetBrainsMonoFamily,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = explanation,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun MockAccountRow(handle: String, subtitle: String, isActive: Boolean) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 12.dp, vertical = 9.dp),
  ) {
    Column {
      Text(text = handle, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily)
      Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (isActive) {
      Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SyncActiveColor, modifier = Modifier.size(20.dp))
    }
  }
}
