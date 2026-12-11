package com.jhdev.github.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlin.math.abs

// Light Mode: Crisp White & Sky/Light Blue Material You Palette
val SkyPrimaryLight = Color(0xFF0284C7)
val OnSkyPrimaryLight = Color(0xFFFFFFFF)
val SkyPrimaryContainerLight = Color(0xFFD6EEFF)
val OnSkyPrimaryContainerLight = Color(0xFF003252)

val SkySecondaryLight = Color(0xFF0EA5E9)
val OnSkySecondaryLight = Color(0xFFFFFFFF)
val SkySecondaryContainerLight = Color(0xFFE6F4FE)
val OnSkySecondaryContainerLight = Color(0xFF0B466B)

val SkyTertiaryLight = Color(0xFF0D9488)
val OnSkyTertiaryLight = Color(0xFFFFFFFF)
val SkyTertiaryContainerLight = Color(0xFFCCFBF1)
val OnSkyTertiaryContainerLight = Color(0xFF064E3B)

val BackgroundLight = Color(0xFFFFFFFF)
val OnBackgroundLight = Color(0xFF0F172A)
val SurfaceLight = Color(0xFFFAFDFF)
val OnSurfaceLight = Color(0xFF0F172A)
val SurfaceVariantLight = Color(0xFFEBF4FC)
val OnSurfaceVariantLight = Color(0xFF475569)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF3F9FF)
val SurfaceContainerLight = Color(0xFFEAF3FD)
val SurfaceContainerHighLight = Color(0xFFDFEEFB)
val SurfaceContainerHighestLight = Color(0xFFD3E7FA)
val OutlineLight = Color(0xFF94B2CC)
val OutlineVariantLight = Color(0xFFD4E6F6)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

// Dark Mode: Deep Midnight Slate & Luminous Sky Blue
val SkyPrimaryDark = Color(0xFF7DD3FC)
val OnSkyPrimaryDark = Color(0xFF00344F)
val SkyPrimaryContainerDark = Color(0xFF075985)
val OnSkyPrimaryContainerDark = Color(0xFFE0F2FE)

val SkySecondaryDark = Color(0xFF38BDF8)
val OnSkySecondaryDark = Color(0xFF002D47)
val SkySecondaryContainerDark = Color(0xFF143554)
val OnSkySecondaryContainerDark = Color(0xFFBAE6FD)

val SkyTertiaryDark = Color(0xFF5EEAD4)
val OnSkyTertiaryDark = Color(0xFF00382F)
val SkyTertiaryContainerDark = Color(0xFF115E59)
val OnSkyTertiaryContainerDark = Color(0xFFCCFBF1)

val BackgroundDark = Color(0xFF0B1220)
val OnBackgroundDark = Color(0xFFF1F5F9)
val SurfaceDark = Color(0xFF0F172A)
val OnSurfaceDark = Color(0xFFF1F5F9)
val SurfaceVariantDark = Color(0xFF1E293B)
val OnSurfaceVariantDark = Color(0xFF94A3B8)
val SurfaceContainerLowestDark = Color(0xFF080E1A)
val SurfaceContainerLowDark = Color(0xFF131D31)
val SurfaceContainerDark = Color(0xFF18243A)
val SurfaceContainerHighDark = Color(0xFF1E2D47)
val SurfaceContainerHighestDark = Color(0xFF263754)
val OutlineDark = Color(0xFF475569)
val OutlineVariantDark = Color(0xFF283852)

val ErrorDark = Color(0xFFF87171)
val OnErrorDark = Color(0xFF450A0A)
val ErrorContainerDark = Color(0xFF7F1D1D)
val OnErrorContainerDark = Color(0xFFFEE2E2)

// Semantic status accents & iPhone-style bento accents
val SyncActiveColor = Color(0xFF10B981)
val StarGoldColor = Color(0xFFF59E0B)
val WarningAmberColor = Color(0xFFD97706)
val BentoObsidianCard = Color(0xFF14171C)
val BentoSkyAccentCard = Color(0xFFA3E0FA)
val BentoSkyBubble = Color(0xFF7DD3FC)
val BentoSoftMint = Color(0xFFBFFCE2)

const val DEFAULT_THEME_SEED_ARGB: Int = 0xFF0284C7.toInt()

data class ThemeColorPreset(
  val name: String,
  val colorArgb: Int,
)

val ThemeColorPresets = listOf(
  ThemeColorPreset("Sky Blue", DEFAULT_THEME_SEED_ARGB),
  ThemeColorPreset("Indigo", 0xFF4F46E5.toInt()),
  ThemeColorPreset("Royal Purple", 0xFF7C3AED.toInt()),
  ThemeColorPreset("Emerald", 0xFF059669.toInt()),
  ThemeColorPreset("Ocean Teal", 0xFF0D9488.toInt()),
  ThemeColorPreset("Crimson", 0xFFE11D48.toInt()),
  ThemeColorPreset("Sunset", 0xFFEA580C.toInt()),
  ThemeColorPreset("Amber", 0xFFD97706.toInt()),
  ThemeColorPreset("Pink", 0xFFDB2777.toInt()),
  ThemeColorPreset("Graphite", 0xFF334155.toInt()),
)

fun generateCustomColorScheme(seedColorArgb: Int, darkTheme: Boolean): ColorScheme {
  val hsl = FloatArray(3)
  ColorUtils.colorToHSL(seedColorArgb, hsl)
  val hue = hsl[0]
  val sat = hsl[1].coerceIn(0.08f, 0.92f)
  val secondaryHue = (hue + 22f) % 360f
  val tertiaryHue = (hue + 68f) % 360f
  val neutralSat = (sat * 0.24f).coerceIn(0.04f, 0.22f)

  fun hslColor(h: Float, s: Float, l: Float): Color =
    Color(ColorUtils.HSLToColor(floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

  return if (!darkTheme) {
    val primary = hslColor(hue, sat.coerceAtLeast(0.35f), hsl[2].coerceIn(0.32f, 0.44f))
    val onPrimary = if (ColorUtils.calculateLuminance(primary.toArgb()) > 0.42) Color(0xFF0F172A) else Color.White
    lightColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = hslColor(hue, (sat * 0.85f).coerceAtMost(0.85f), 0.90f),
      onPrimaryContainer = hslColor(hue, sat.coerceAtLeast(0.40f), 0.16f),
      secondary = hslColor(secondaryHue, (sat * 0.72f).coerceIn(0.25f, 0.80f), 0.42f),
      onSecondary = Color.White,
      secondaryContainer = hslColor(secondaryHue, (sat * 0.65f).coerceAtMost(0.75f), 0.92f),
      onSecondaryContainer = hslColor(secondaryHue, 0.55f, 0.18f),
      tertiary = hslColor(tertiaryHue, (sat * 0.78f).coerceIn(0.35f, 0.85f), 0.36f),
      onTertiary = Color.White,
      tertiaryContainer = hslColor(tertiaryHue, 0.70f, 0.90f),
      onTertiaryContainer = hslColor(tertiaryHue, 0.65f, 0.16f),
      background = Color(0xFFFFFFFF),
      onBackground = hslColor(hue, neutralSat * 0.6f, 0.10f),
      surface = hslColor(hue, neutralSat * 0.5f, 0.99f),
      onSurface = hslColor(hue, neutralSat * 0.6f, 0.10f),
      surfaceVariant = hslColor(hue, neutralSat * 1.15f, 0.93f),
      onSurfaceVariant = hslColor(hue, neutralSat * 0.75f, 0.36f),
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = hslColor(hue, neutralSat * 1.1f, 0.97f),
      surfaceContainer = hslColor(hue, neutralSat * 1.2f, 0.94f),
      surfaceContainerHigh = hslColor(hue, neutralSat * 1.25f, 0.91f),
      surfaceContainerHighest = hslColor(hue, neutralSat * 1.3f, 0.88f),
      outline = hslColor(hue, neutralSat * 1.2f, 0.64f),
      outlineVariant = hslColor(hue, neutralSat * 1.2f, 0.86f),
      error = ErrorLight,
      onError = OnErrorLight,
      errorContainer = ErrorContainerLight,
      onErrorContainer = OnErrorContainerLight,
    )
  } else {
    val primary = hslColor(hue, sat.coerceIn(0.45f, 0.90f), 0.73f)
    darkColorScheme(
      primary = primary,
      onPrimary = hslColor(hue, sat.coerceAtLeast(0.45f), 0.14f),
      primaryContainer = hslColor(hue, (sat * 0.85f).coerceIn(0.35f, 0.82f), 0.27f),
      onPrimaryContainer = hslColor(hue, 0.85f, 0.92f),
      secondary = hslColor(secondaryHue, (sat * 0.78f).coerceIn(0.35f, 0.82f), 0.69f),
      onSecondary = hslColor(secondaryHue, 0.60f, 0.14f),
      secondaryContainer = hslColor(secondaryHue, 0.50f, 0.23f),
      onSecondaryContainer = hslColor(secondaryHue, 0.80f, 0.89f),
      tertiary = hslColor(tertiaryHue, 0.72f, 0.70f),
      onTertiary = hslColor(tertiaryHue, 0.65f, 0.14f),
      tertiaryContainer = hslColor(tertiaryHue, 0.52f, 0.24f),
      onTertiaryContainer = hslColor(tertiaryHue, 0.82f, 0.90f),
      background = hslColor(hue, neutralSat, 0.06f),
      onBackground = hslColor(hue, neutralSat * 0.4f, 0.95f),
      surface = hslColor(hue, neutralSat, 0.09f),
      onSurface = hslColor(hue, neutralSat * 0.4f, 0.95f),
      surfaceVariant = hslColor(hue, neutralSat * 1.1f, 0.16f),
      onSurfaceVariant = hslColor(hue, neutralSat * 0.55f, 0.68f),
      surfaceContainerLowest = hslColor(hue, neutralSat, 0.05f),
      surfaceContainerLow = hslColor(hue, neutralSat * 1.05f, 0.11f),
      surfaceContainer = hslColor(hue, neutralSat * 1.1f, 0.14f),
      surfaceContainerHigh = hslColor(hue, neutralSat * 1.15f, 0.18f),
      surfaceContainerHighest = hslColor(hue, neutralSat * 1.2f, 0.22f),
      outline = hslColor(hue, neutralSat * 0.8f, 0.36f),
      outlineVariant = hslColor(hue, neutralSat * 0.95f, 0.22f),
      error = ErrorDark,
      onError = OnErrorDark,
      errorContainer = ErrorContainerDark,
      onErrorContainer = OnErrorContainerDark,
    )
  }
}

fun languageDotColor(language: String?): Color {
  val key = language?.trim()?.lowercase().orEmpty()
  if (key.isEmpty()) return Color(0xFF94A3B8)
  return when (key) {
    "kotlin" -> Color(0xFFA97BFF)
    "java" -> Color(0xFFB07219)
    "python" -> Color(0xFF3572A5)
    "javascript" -> Color(0xFFF1E05A)
    "typescript" -> Color(0xFF3178C6)
    "swift" -> Color(0xFFF05138)
    "rust" -> Color(0xFFDEA584)
    "go" -> Color(0xFF00ADD8)
    "dart" -> Color(0xFF00B4AB)
    "c" -> Color(0xFF555555)
    "c++", "cpp" -> Color(0xFFF34B7D)
    "c#", "csharp" -> Color(0xFF178600)
    "php" -> Color(0xFF4F5D95)
    "ruby" -> Color(0xFF701516)
    "html" -> Color(0xFFE34C26)
    "css" -> Color(0xFF563D7C)
    "scss", "sass" -> Color(0xFFC6538C)
    "shell", "bash", "sh" -> Color(0xFF89E051)
    "powershell" -> Color(0xFF012456)
    "vue" -> Color(0xFF41B883)
    "svelte" -> Color(0xFFFF3E00)
    "jupyter notebook" -> Color(0xFFDA5B0B)
    "objective-c" -> Color(0xFF438EFF)
    "scala" -> Color(0xFFC22D40)
    "r" -> Color(0xFF198CE7)
    "lua" -> Color(0xFF000080)
    "perl" -> Color(0xFF0298C3)
    "haskell" -> Color(0xFF5E5086)
    "elixir" -> Color(0xFF6E4A7E)
    "groovy", "gradle" -> Color(0xFF4298B8)
    "dockerfile" -> Color(0xFF384D54)
    "makefile", "cmake" -> Color(0xFF427819)
    "yaml", "yml" -> Color(0xFFCB171E)
    "json" -> Color(0xFF292929)
    "xml" -> Color(0xFF0060AC)
    "markdown" -> Color(0xFF083FA1)
    "sql", "plsql" -> Color(0xFFE38C00)
    "assembly" -> Color(0xFF6E4C13)
    "other" -> Color(0xFF64748B)
    else -> {
      val hash = abs(key.hashCode())
      val hue = (hash % 360).toFloat()
      val sat = 0.58f + ((hash / 360) % 25) / 100f
      val light = 0.48f + ((hash / 9000) % 14) / 100f
      Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, light)))
    }
  }
}
