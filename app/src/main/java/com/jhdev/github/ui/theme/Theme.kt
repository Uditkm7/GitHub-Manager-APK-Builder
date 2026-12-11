package com.jhdev.github.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemePreference {
  SYSTEM,
  LIGHT,
  DARK,
}

private val RepoPulseLightColorScheme = lightColorScheme(
  primary = SkyPrimaryLight,
  onPrimary = OnSkyPrimaryLight,
  primaryContainer = SkyPrimaryContainerLight,
  onPrimaryContainer = OnSkyPrimaryContainerLight,
  secondary = SkySecondaryLight,
  onSecondary = OnSkySecondaryLight,
  secondaryContainer = SkySecondaryContainerLight,
  onSecondaryContainer = OnSkySecondaryContainerLight,
  tertiary = SkyTertiaryLight,
  onTertiary = OnSkyTertiaryLight,
  tertiaryContainer = SkyTertiaryContainerLight,
  onTertiaryContainer = OnSkyTertiaryContainerLight,
  background = BackgroundLight,
  onBackground = OnBackgroundLight,
  surface = SurfaceLight,
  onSurface = OnSurfaceLight,
  surfaceVariant = SurfaceVariantLight,
  onSurfaceVariant = OnSurfaceVariantLight,
  surfaceContainerLowest = SurfaceContainerLowestLight,
  surfaceContainerLow = SurfaceContainerLowLight,
  surfaceContainer = SurfaceContainerLight,
  surfaceContainerHigh = SurfaceContainerHighLight,
  surfaceContainerHighest = SurfaceContainerHighestLight,
  outline = OutlineLight,
  outlineVariant = OutlineVariantLight,
  error = ErrorLight,
  onError = OnErrorLight,
  errorContainer = ErrorContainerLight,
  onErrorContainer = OnErrorContainerLight,
)

private val RepoPulseDarkColorScheme = darkColorScheme(
  primary = SkyPrimaryDark,
  onPrimary = OnSkyPrimaryDark,
  primaryContainer = SkyPrimaryContainerDark,
  onPrimaryContainer = OnSkyPrimaryContainerDark,
  secondary = SkySecondaryDark,
  onSecondary = OnSkySecondaryDark,
  secondaryContainer = SkySecondaryContainerDark,
  onSecondaryContainer = OnSkySecondaryContainerDark,
  tertiary = SkyTertiaryDark,
  onTertiary = OnSkyTertiaryDark,
  tertiaryContainer = SkyTertiaryContainerDark,
  onTertiaryContainer = OnSkyTertiaryContainerDark,
  background = BackgroundDark,
  onBackground = OnBackgroundDark,
  surface = SurfaceDark,
  onSurface = OnSurfaceDark,
  surfaceVariant = SurfaceVariantDark,
  onSurfaceVariant = OnSurfaceVariantDark,
  surfaceContainerLowest = SurfaceContainerLowestDark,
  surfaceContainerLow = SurfaceContainerLowDark,
  surfaceContainer = SurfaceContainerDark,
  surfaceContainerHigh = SurfaceContainerHighDark,
  surfaceContainerHighest = SurfaceContainerHighestDark,
  outline = OutlineDark,
  outlineVariant = OutlineVariantDark,
  error = ErrorDark,
  onError = OnErrorDark,
  errorContainer = ErrorContainerDark,
  onErrorContainer = OnErrorContainerDark,
)

@Composable
fun RepoPulseTheme(
  themePreference: ThemePreference = ThemePreference.SYSTEM,
  useDynamicColor: Boolean = false,
  seedColorArgb: Int = DEFAULT_THEME_SEED_ARGB,
  content: @Composable () -> Unit,
) {
  val darkTheme = when (themePreference) {
    ThemePreference.SYSTEM -> isSystemInDarkTheme()
    ThemePreference.LIGHT -> false
    ThemePreference.DARK -> true
  }

  val context = LocalContext.current
  val colorScheme = when {
    useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    seedColorArgb != DEFAULT_THEME_SEED_ARGB && seedColorArgb != 0 -> {
      generateCustomColorScheme(seedColorArgb, darkTheme)
    }
    darkTheme -> RepoPulseDarkColorScheme
    else -> RepoPulseLightColorScheme
  }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
      }
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = RepoPulseTypography,
    shapes = RepoPulseShapes,
    content = content,
  )
}
