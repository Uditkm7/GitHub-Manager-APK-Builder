package com.jhdev.github.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as dayNightColorProvider
import androidx.glance.unit.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.jhdev.github.MainActivity
import com.jhdev.github.R
import com.jhdev.github.data.local.AppPreferences
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.local.RepoPulseDatabase
import com.jhdev.github.data.repository.GitHubRepository
import com.jhdev.github.ui.components.formatShortTime
import kotlinx.coroutines.flow.first

const val EXTRA_WIDGET_ACTION = "extra_widget_action"
const val EXTRA_WIDGET_REPO_OWNER = "extra_widget_repo_owner"
const val EXTRA_WIDGET_REPO_NAME = "extra_widget_repo_name"

const val WIDGET_ACTION_NEW_REPO = "new_repo"
const val WIDGET_ACTION_IMPORT_ZIP = "import_zip"
const val WIDGET_ACTION_OPEN_REPO = "open_repo"

class RefreshWidgetAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val repository = GitHubRepository.getInstance(context)
    repository.syncRepositories(forceRefresh = true)
    RepoPulseWidget().updateAll(context)
  }
}

class RepoPulseWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = RepoPulseWidget()
}

class RepoPulseWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Exact

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val prefs = AppPreferences(context)
    val db = RepoPulseDatabase.getInstance(context)
    val session = prefs.sessionFlow.first()
    val allRepos = db.repoDao().getTopRepos(limit = 30)

    val pinnedEntities = session.pinnedRepos.mapNotNull { fullName ->
      allRepos.firstOrNull { it.fullName == fullName }
    }
    val displayRepos = if (pinnedEntities.isNotEmpty()) {
      pinnedEntities.take(3)
    } else {
      allRepos.take(3)
    }

    provideContent {
      GlanceTheme {
        WidgetContent(
          context = context,
          userLogin = session.userLogin,
          lastSyncMs = session.lastSyncTimestampMs,
          repos = displayRepos,
        )
      }
    }
  }

  @Composable
  private fun WidgetContent(
    context: Context,
    userLogin: String,
    lastSyncMs: Long,
    repos: List<CachedRepoEntity>,
  ) {
    val bgColor = dayNightColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF0F172A))
    val cardColor = dayNightColorProvider(day = Color(0xFFEAF3FD), night = Color(0xFF18243A))
    val primaryColor = dayNightColorProvider(day = Color(0xFF0284C7), night = Color(0xFF7DD3FC))
    val textPrimary = dayNightColorProvider(day = Color(0xFF0F172A), night = Color(0xFFF1F5F9))
    val textSecondary = dayNightColorProvider(day = Color(0xFF475569), night = Color(0xFF94A3B8))
    val onPrimary = dayNightColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF00344F))

    Column(
      modifier = GlanceModifier
        .fillMaxSize()
        .background(bgColor)
        .cornerRadius(22.dp)
        .padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier.fillMaxWidth(),
      ) {
        Column(
          modifier = GlanceModifier
            .defaultWeight()
            .clickable(
              actionStartActivity(
                Intent(context, MainActivity::class.java).apply {
                  flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
              )
            ),
        ) {
          Text(
            text = if (userLogin.isBlank()) "GitHub Pro" else "@$userLogin",
            style = TextStyle(
              color = textPrimary,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
          )
          Text(
            text = if (lastSyncMs > 0L) "Synced ${formatShortTime(lastSyncMs)}" else "Tap to connect GitHub",
            style = TextStyle(color = textSecondary, fontSize = 11.sp),
            maxLines = 1,
          )
        }

        WidgetIconButton(
          iconRes = R.drawable.ic_widget_sync,
          contentDescription = "Sync now",
          bg = primaryColor,
          tint = onPrimary,
          onClick = actionRunCallback<RefreshWidgetAction>(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        WidgetIconButton(
          iconRes = R.drawable.ic_widget_add,
          contentDescription = "New repository",
          bg = cardColor,
          tint = primaryColor,
          onClick = actionStartActivity(
            Intent(context, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
              putExtra(EXTRA_WIDGET_ACTION, WIDGET_ACTION_NEW_REPO)
            }
          ),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        WidgetIconButton(
          iconRes = R.drawable.ic_widget_import,
          contentDescription = "Import ZIP",
          bg = cardColor,
          tint = primaryColor,
          onClick = actionStartActivity(
            Intent(context, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
              putExtra(EXTRA_WIDGET_ACTION, WIDGET_ACTION_IMPORT_ZIP)
            }
          ),
        )
      }

      Spacer(modifier = GlanceModifier.height(8.dp))

      if (repos.isEmpty()) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = GlanceModifier
            .fillMaxSize()
            .background(cardColor)
            .cornerRadius(14.dp)
            .clickable(
              actionStartActivity(
                Intent(context, MainActivity::class.java).apply {
                  flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
              )
            )
            .padding(10.dp),
        ) {
          Text(
            text = "Sign in to pin GitHub projects here",
            style = TextStyle(color = textSecondary, fontSize = 12.sp),
          )
        }
      } else {
        Column(modifier = GlanceModifier.fillMaxWidth()) {
          repos.forEachIndexed { idx, repo ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = GlanceModifier
                .fillMaxWidth()
                .background(cardColor)
                .cornerRadius(12.dp)
                .clickable(
                  actionStartActivity(
                    Intent(context, MainActivity::class.java).apply {
                      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                      putExtra(EXTRA_WIDGET_ACTION, WIDGET_ACTION_OPEN_REPO)
                      putExtra(EXTRA_WIDGET_REPO_OWNER, repo.ownerLogin)
                      putExtra(EXTRA_WIDGET_REPO_NAME, repo.name)
                    }
                  )
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = repo.name,
                style = TextStyle(
                  color = textPrimary,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
              )
              Spacer(modifier = GlanceModifier.width(6.dp))
              Text(
                text = "${repo.language.ifBlank { repo.defaultBranch }} • ★${repo.starsCount}",
                style = TextStyle(color = primaryColor, fontSize = 11.sp),
                maxLines = 1,
              )
            }
            if (idx < repos.lastIndex) {
              Spacer(modifier = GlanceModifier.height(5.dp))
            }
          }
        }
      }
    }
  }

  @Composable
  private fun WidgetIconButton(
    iconRes: Int,
    contentDescription: String,
    bg: ColorProvider,
    tint: ColorProvider,
    onClick: androidx.glance.action.Action,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = GlanceModifier
        .size(32.dp)
        .background(bg)
        .cornerRadius(10.dp)
        .clickable(onClick),
    ) {
      Image(
        provider = ImageProvider(iconRes),
        contentDescription = contentDescription,
        colorFilter = ColorFilter.tint(tint),
        modifier = GlanceModifier.size(18.dp),
      )
    }
  }
}
