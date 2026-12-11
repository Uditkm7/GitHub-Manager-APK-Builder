package com.jhdev.github.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.local.SyncActivityEntity
import com.jhdev.github.data.remote.GitHubEventDto
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.ThemeColorPresets
import com.jhdev.github.ui.theme.generateCustomColorScheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TrackerViewMode(val label: String) {
  CALENDAR("Monthly Grid"),
  TREND_30("30d Trend"),
  TREND_7("7d Trend"),
}

private data class DayBreakdown(
  val remoteEvents: Int = 0,
  val repoPushes: Int = 0,
  val localActions: Int = 0,
) {
  val total: Int get() = remoteEvents + repoPushes + localActions
}

@Composable
fun MonthlyContributionTracker(
  events: List<GitHubEventDto>,
  repos: List<CachedRepoEntity>,
  syncActivities: List<SyncActivityEntity>,
  modifier: Modifier = Modifier,
) {
  var viewMode by remember { mutableStateOf(TrackerViewMode.CALENDAR) }
  var monthOffset by remember { mutableIntStateOf(0) }
  var selectedDayKey by remember { mutableStateOf<String?>(null) }

  val dayMap = remember(events, repos, syncActivities) {
    buildContributionDayMap(events, repos, syncActivities)
  }

  val displayCal = remember(monthOffset) {
    Calendar.getInstance().apply {
      set(Calendar.DAY_OF_MONTH, 1)
      add(Calendar.MONTH, monthOffset)
    }
  }
  val monthTitle = remember(displayCal) {
    SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(displayCal.time)
  }
  val daysInMonth = remember(displayCal) {
    displayCal.getActualMaximum(Calendar.DAY_OF_MONTH)
  }
  val leadingEmptyCells = remember(displayCal) {
    // Monday-first grid (Mon=0..Sun=6)
    val dow = displayCal.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
    (dow + 5) % 7
  }
  val monthPrefix = remember(displayCal) {
    SimpleDateFormat("yyyy-MM-", Locale.US).format(displayCal.time)
  }

  val monthDayKeys = remember(monthPrefix, daysInMonth) {
    (1..daysInMonth).map { day -> "$monthPrefix${day.toString().padStart(2, '0')}" }
  }
  val monthTotal = remember(dayMap, monthDayKeys) {
    monthDayKeys.sumOf { dayMap[it]?.total ?: 0 }
  }
  val monthActiveDays = remember(dayMap, monthDayKeys) {
    monthDayKeys.count { (dayMap[it]?.total ?: 0) > 0 }
  }
  val bestStreak = remember(dayMap, monthDayKeys) {
    var best = 0
    var current = 0
    monthDayKeys.forEach { key ->
      if ((dayMap[key]?.total ?: 0) > 0) {
        current++
        if (current > best) best = current
      } else {
        current = 0
      }
    }
    best
  }

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shadowElevation = 2.dp,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.CalendarMonth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Monthly GitHub Track",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = {
              monthOffset -= 1
              selectedDayKey = null
            },
            modifier = Modifier.size(34.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
          }
          Text(
            text = monthTitle,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          IconButton(
            onClick = {
              if (monthOffset < 0) {
                monthOffset += 1
                selectedDayKey = null
              }
            },
            enabled = monthOffset < 0,
            modifier = Modifier.size(34.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        TrackerStatPill(label = "Month Total", value = "$monthTotal", modifier = Modifier.weight(1f))
        TrackerStatPill(label = "Active Days", value = "$monthActiveDays/$daysInMonth", modifier = Modifier.weight(1f))
        TrackerStatPill(label = "Best Streak", value = "${bestStreak}d", modifier = Modifier.weight(1f))
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()),
      ) {
        TrackerViewMode.entries.forEach { mode ->
          FilterChip(
            selected = viewMode == mode,
            onClick = { viewMode = mode },
            shape = RoundedCornerShape(50),
            label = { Text(mode.label, maxLines = 1) },
          )
        }
      }

      when (viewMode) {
        TrackerViewMode.CALENDAR -> {
          val weekDays = listOf("M", "T", "W", "T", "F", "S", "S")
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            weekDays.forEach { d ->
              Text(
                text = d,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
              )
            }
          }

          val totalSlots = leadingEmptyCells + daysInMonth
          val rowsCount = (totalSlots + 6) / 7
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0 until rowsCount) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                for (c in 0 until 7) {
                  val slotIdx = r * 7 + c
                  val dayNum = slotIdx - leadingEmptyCells + 1
                  if (dayNum in 1..daysInMonth) {
                    val key = "$monthPrefix${dayNum.toString().padStart(2, '0')}"
                    val breakdown = dayMap[key] ?: DayBreakdown()
                    val count = breakdown.total
                    val isSelected = selectedDayKey == key
                    val cellColor = when {
                      count == 0 -> MaterialTheme.colorScheme.surfaceContainerLow
                      count == 1 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                      count in 2..3 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
                      count in 4..6 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                      else -> MaterialTheme.colorScheme.primary
                    }
                    val textColor = if (count >= 4) {
                      MaterialTheme.colorScheme.onPrimary
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    }

                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(cellColor)
                        .border(
                          width = if (isSelected) 2.dp else 0.7.dp,
                          color = if (isSelected) MaterialTheme.colorScheme.tertiary
                          else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                          shape = RoundedCornerShape(8.dp),
                        )
                        .clickable {
                          selectedDayKey = if (selectedDayKey == key) null else key
                        },
                    ) {
                      Text(
                        text = dayNum.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal,
                        color = textColor,
                      )
                    }
                  } else {
                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                  }
                }
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(6.dp))
            listOf(
              MaterialTheme.colorScheme.surfaceContainerLow,
              MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
              MaterialTheme.colorScheme.primary.copy(alpha = 0.50f),
              MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
              MaterialTheme.colorScheme.primary,
            ).forEach { swatch ->
              Box(
                modifier = Modifier
                  .padding(horizontal = 2.dp)
                  .size(12.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(swatch)
                  .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(3.dp)),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }

          AnimatedVisibility(visible = selectedDayKey != null) {
            selectedDayKey?.let { key ->
              val info = dayMap[key] ?: DayBreakdown()
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "$key: ${info.total} total (${info.remoteEvents} events, ${info.repoPushes} repo pushes, ${info.localActions} app actions)",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
          }
        }

        TrackerViewMode.TREND_30 -> {
          val series = remember(dayMap) { buildRollingSeries(dayMap, days = 30, labelStep = 6) }
          IosActivityCurveChart(
            dayLabels = series.labels,
            values = series.values,
            peakLabel = "Peak ${series.peak}/day",
            latestLabel = "${series.sum} events (30d)",
          )
        }

        TrackerViewMode.TREND_7 -> {
          val series = remember(dayMap) { buildRollingSeries(dayMap, days = 7, labelStep = 1) }
          IosActivityCurveChart(
            dayLabels = series.labels,
            values = series.values,
            peakLabel = "Peak ${series.peak}/day",
            latestLabel = "${series.sum} events (7d)",
          )
        }
      }
    }
  }
}

@Composable
private fun TrackerStatPill(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private data class RollingSeries(
  val labels: List<String>,
  val values: List<Float>,
  val peak: Int,
  val sum: Int,
)

private fun buildContributionDayMap(
  events: List<GitHubEventDto>,
  repos: List<CachedRepoEntity>,
  syncActivities: List<SyncActivityEntity>,
): Map<String, DayBreakdown> {
  val map = linkedMapOf<String, DayBreakdown>()
  val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

  events.forEach { ev ->
    val day = ev.createdAt.take(10)
    if (day.length == 10) {
      val prev = map[day] ?: DayBreakdown()
      map[day] = prev.copy(remoteEvents = prev.remoteEvents + 1)
    }
  }

  repos.forEach { repo ->
    val day = repo.pushedAt.take(10)
    if (day.length == 10) {
      val prev = map[day] ?: DayBreakdown()
      map[day] = prev.copy(repoPushes = prev.repoPushes + 1)
    }
  }

  syncActivities
    .filter { it.category != "ERROR" && it.timestampMs > 0L }
    .forEach { act ->
      val day = fmt.format(Date(act.timestampMs))
      val prev = map[day] ?: DayBreakdown()
      map[day] = prev.copy(localActions = prev.localActions + 1)
    }

  return map
}

private fun buildRollingSeries(
  dayMap: Map<String, DayBreakdown>,
  days: Int,
  labelStep: Int,
): RollingSeries {
  val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  val shortFmt = if (days <= 7) {
    SimpleDateFormat("EEE", Locale.US)
  } else {
    SimpleDateFormat("MM/dd", Locale.US)
  }
  val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -(days - 1)) }
  val values = mutableListOf<Float>()
  val labels = mutableListOf<String>()

  for (i in 0 until days) {
    val key = dateFmt.format(cal.time)
    val count = dayMap[key]?.total ?: 0
    values.add(count.toFloat())
    if (i % labelStep == 0 || i == days - 1) {
      labels.add(shortFmt.format(cal.time))
    }
    cal.add(Calendar.DAY_OF_YEAR, 1)
  }

  val peak = values.maxOrNull()?.toInt() ?: 0
  val sum = values.sum().toInt()
  return RollingSeries(labels = labels, values = values, peak = peak, sum = sum)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomThemeColorDialog(
  currentSeedArgb: Int,
  onDismiss: () -> Unit,
  onApplyColor: (Int) -> Unit,
) {
  val initialHsl = remember(currentSeedArgb) {
    FloatArray(3).also { ColorUtils.colorToHSL(currentSeedArgb, it) }
  }
  var hue by remember(currentSeedArgb) { mutableFloatStateOf(initialHsl[0]) }
  var saturation by remember(currentSeedArgb) { mutableFloatStateOf(initialHsl[1].coerceIn(0.15f, 0.95f)) }
  var lightness by remember(currentSeedArgb) { mutableFloatStateOf(initialHsl[2].coerceIn(0.24f, 0.65f)) }
  var hexInput by remember(currentSeedArgb) {
    mutableStateOf(String.format("#%06X", 0xFFFFFF and currentSeedArgb))
  }

  val previewArgb = remember(hue, saturation, lightness) {
    ColorUtils.HSLToColor(floatArrayOf(hue, saturation, lightness))
  }
  val previewLight = remember(previewArgb) { generateCustomColorScheme(previewArgb, darkTheme = false) }
  val previewDark = remember(previewArgb) { generateCustomColorScheme(previewArgb, darkTheme = true) }

  fun syncHexFromHsl(h: Float, s: Float, l: Float) {
    val argb = ColorUtils.HSLToColor(floatArrayOf(h, s, l))
    hexInput = String.format("#%06X", 0xFFFFFF and argb)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Palette, contentDescription = null, tint = Color(previewArgb))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Custom Theme Studio", fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          ThemePreviewMiniCard(
            title = "Light Preview",
            scheme = previewLight,
            modifier = Modifier.weight(1f),
          )
          ThemePreviewMiniCard(
            title = "Dark Preview",
            scheme = previewDark,
            modifier = Modifier.weight(1f),
          )
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ThemeColorPresets.forEach { preset ->
            val selected = (preset.colorArgb and 0xFFFFFF) == (previewArgb and 0xFFFFFF)
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(preset.colorArgb))
                .border(
                  width = if (selected) 2.5.dp else 1.dp,
                  color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                  shape = CircleShape,
                )
                .clickable {
                  val hsl = FloatArray(3)
                  ColorUtils.colorToHSL(preset.colorArgb, hsl)
                  hue = hsl[0]
                  saturation = hsl[1].coerceIn(0.15f, 0.95f)
                  lightness = hsl[2].coerceIn(0.24f, 0.65f)
                  hexInput = String.format("#%06X", 0xFFFFFF and preset.colorArgb)
                },
            )
          }
        }

        Column {
          Text("Hue (${hue.toInt()}°)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = hue,
            onValueChange = {
              hue = it
              syncHexFromHsl(it, saturation, lightness)
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(
              thumbColor = Color(previewArgb),
              activeTrackColor = Color(previewArgb),
            ),
          )
          Text("Saturation (${(saturation * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = saturation,
            onValueChange = {
              saturation = it
              syncHexFromHsl(hue, it, lightness)
            },
            valueRange = 0.08f..0.95f,
            colors = SliderDefaults.colors(
              thumbColor = Color(previewArgb),
              activeTrackColor = Color(previewArgb),
            ),
          )
          Text("Tone (${(lightness * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
          Slider(
            value = lightness,
            onValueChange = {
              lightness = it
              syncHexFromHsl(hue, saturation, it)
            },
            valueRange = 0.22f..0.68f,
            colors = SliderDefaults.colors(
              thumbColor = Color(previewArgb),
              activeTrackColor = Color(previewArgb),
            ),
          )
        }

        OutlinedTextField(
          value = hexInput,
          onValueChange = { raw ->
            hexInput = raw.uppercase()
            val cleaned = raw.trim().removePrefix("#")
            if (cleaned.length == 6) {
              runCatching {
                val parsed = (0xFF000000.toInt() or cleaned.toInt(16))
                val hsl = FloatArray(3)
                ColorUtils.colorToHSL(parsed, hsl)
                hue = hsl[0]
                saturation = hsl[1].coerceIn(0.08f, 0.95f)
                lightness = hsl[2].coerceIn(0.22f, 0.68f)
              }
            }
          },
          label = { Text("Hex Color (#RRGGBB)") },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
          leadingIcon = {
            Box(
              modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(previewArgb)),
            )
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_theme_hex_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onApplyColor(previewArgb) },
        modifier = Modifier.testTag("apply_custom_theme_button"),
      ) {
        Text("Apply Color")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun ThemePreviewMiniCard(
  title: String,
  scheme: androidx.compose.material3.ColorScheme,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = scheme.background,
    modifier = modifier.border(1.dp, scheme.outlineVariant, RoundedCornerShape(14.dp)),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(10.dp),
    ) {
      Text(title, style = MaterialTheme.typography.labelSmall, color = scheme.onBackground, fontWeight = FontWeight.Bold)
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = scheme.primaryContainer,
      ) {
        Text(
          text = "Accent Card",
          style = MaterialTheme.typography.labelSmall,
          color = scheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.height(10.dp).weight(1f).clip(CircleShape).background(scheme.primary))
        Box(modifier = Modifier.height(10.dp).weight(1f).clip(CircleShape).background(scheme.tertiary))
      }
    }
  }
}
