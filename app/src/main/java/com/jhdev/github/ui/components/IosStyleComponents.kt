package com.jhdev.github.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhdev.github.ui.theme.BentoObsidianCard
import com.jhdev.github.ui.theme.JetBrainsMonoFamily

/**
 * iPhone-like tactile spring scale modifier with subtle haptic feedback.
 */
fun Modifier.bounceClick(
  enabled: Boolean = true,
  scaleDown: Float = 0.96f,
  onClick: () -> Unit,
): Modifier = composed {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current
  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled) scaleDown else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium,
    ),
    label = "ios_bounce_scale",
  )

  this
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .clickable(
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      onClick = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      },
    )
}

@Composable
fun IosPillSearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  onSubmit: (() -> Unit)? = null,
  trailingSlot: @Composable (() -> Unit)? = null,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  Surface(
    shape = RoundedCornerShape(50),
    color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White,
    shadowElevation = if (isDark) 0.dp else 4.dp,
    modifier = modifier
      .fillMaxWidth()
      .height(52.dp)
      .border(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(50),
      ),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 16.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = "Search",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.weight(1f),
      ) {
        if (query.isEmpty()) {
          Text(
            text = placeholder,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
          ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onSubmit?.invoke() }),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (query.isNotEmpty()) {
        IconButton(
          onClick = { onQueryChange("") },
          modifier = Modifier.size(32.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Clear search",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      trailingSlot?.invoke()
    }
  }
}

@Composable
fun BentoHeroCard(
  title: String,
  subtitle: String,
  badgeText: String,
  actionIcon: ImageVector,
  isDarkHero: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isSystemDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val containerColor = when {
    isDarkHero -> MaterialTheme.colorScheme.inverseSurface
    isSystemDark -> MaterialTheme.colorScheme.surfaceContainerHigh
    else -> MaterialTheme.colorScheme.surfaceContainerLowest
  }
  val titleColor = if (isDarkHero) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface
  val subtitleColor = if (isDarkHero) {
    MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.74f)
  } else {
    MaterialTheme.colorScheme.onSurfaceVariant
  }
  val pillBg = if (isDarkHero) {
    MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.14f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = containerColor,
    shadowElevation = if (isDarkHero || isSystemDark) 2.dp else 6.dp,
    modifier = modifier
      .defaultMinSize(minHeight = 148.dp)
      .border(
        width = 1.dp,
        color = if (isDarkHero) {
          MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        } else {
          MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        },
        shape = RoundedCornerShape(24.dp),
      )
      .bounceClick(onClick = onClick),
  ) {
    Column(
      verticalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ExpandableTextBlock(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = titleColor,
          collapsedLines = 2,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = subtitleColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(18.dp))

      Surface(
        shape = RoundedCornerShape(50),
        color = pillBg,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelMedium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(32.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = actionIcon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun SkyHighlightFeaturedCard(
  title: String,
  subtitle: String,
  chipPrimary: String,
  chipSecondary: String,
  actionIcon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  quickActionContent: (@Composable () -> Unit)? = null,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val cardColor = MaterialTheme.colorScheme.primaryContainer
  val textColor = MaterialTheme.colorScheme.onPrimaryContainer
  val pillColor = if (isDark) MaterialTheme.colorScheme.surface.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.88f)
  val pillText = MaterialTheme.colorScheme.onSurface

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = cardColor,
    shadowElevation = if (isDark) 2.dp else 4.dp,
    modifier = modifier
      .fillMaxWidth()
      .bounceClick(onClick = onClick),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (subtitle.isNotBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = textColor.copy(alpha = 0.80f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = RoundedCornerShape(50), color = pillColor) {
              Text(
                text = chipPrimary,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = pillText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
            Surface(shape = RoundedCornerShape(50), color = pillColor) {
              Text(
                text = chipSecondary,
                style = MaterialTheme.typography.labelSmall,
                color = pillText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          shadowElevation = 2.dp,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = actionIcon,
              contentDescription = title,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      if (quickActionContent != null) {
        quickActionContent()
      }
    }
  }
}

@Composable
fun IosActivityCurveChart(
  dayLabels: List<String>,
  values: List<Float>,
  peakLabel: String,
  latestLabel: String,
  modifier: Modifier = Modifier,
) {
  val safeValues = if (values.size >= 2) values else listOf(1f, 3f, 2f, 5f, 4f, 6f, 5f)
  val safeLabels = if (dayLabels.size == safeValues.size) dayLabels else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
  val animProgress = remember(safeValues) { Animatable(0f) }

  LaunchedEffect(safeValues) {
    animProgress.snapTo(0f)
    animProgress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
    )
  }

  val lineColor = MaterialTheme.colorScheme.primary
  val accentMint = MaterialTheme.colorScheme.tertiary
  val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
  val dotBorder = MaterialTheme.colorScheme.surface
  val peakIdx = remember(safeValues) { safeValues.indices.maxByOrNull { safeValues[it] } ?: 0 }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.tertiaryContainer,
      ) {
        Text(
          text = "• $peakLabel",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
      Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Text(
          text = "• $latestLabel",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(128.dp),
    ) {
      val w = size.width
      val h = size.height
      val topPad = 14.dp.toPx()
      val bottomPad = 10.dp.toPx()
      val chartHeight = (h - topPad - bottomPad).coerceAtLeast(10f)
      val maxVal = (safeValues.maxOrNull() ?: 1f).coerceAtLeast(1f)

      val points = safeValues.mapIndexed { index, v ->
        val x = if (safeValues.size == 1) w / 2f else (index.toFloat() / (safeValues.size - 1)) * w
        val normalized = (v / maxVal).coerceIn(0f, 1f)
        val y = topPad + chartHeight * (1f - normalized)
        Offset(x, y)
      }

      // Vertical subtle dashed guides
      val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
      points.forEach { pt ->
        drawLine(
          color = gridColor,
          start = Offset(pt.x, topPad * 0.5f),
          end = Offset(pt.x, h - bottomPad),
          strokeWidth = 1.dp.toPx(),
          pathEffect = dashEffect,
        )
      }

      val linePath = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 0 until points.lastIndex) {
          val p0 = points[i]
          val p1 = points[i + 1]
          val cx = (p0.x + p1.x) / 2f
          cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
        }
      }

      val fillPath = Path().apply {
        addPath(linePath)
        lineTo(points.last().x, h - bottomPad)
        lineTo(points.first().x, h - bottomPad)
        close()
      }

      clipRect(right = w * animProgress.value) {
        drawPath(
          path = fillPath,
          brush = Brush.verticalGradient(
            colors = listOf(
              lineColor.copy(alpha = 0.28f),
              lineColor.copy(alpha = 0.02f),
            ),
            startY = topPad,
            endY = h - bottomPad,
          ),
        )
        drawPath(
          path = linePath,
          color = lineColor,
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      if (animProgress.value > 0.7f) {
        val peakPt = points[peakIdx]
        val lastPt = points.last()
        listOf(peakPt to accentMint, lastPt to lineColor).forEach { (pt, color) ->
          drawCircle(color = dotBorder, radius = 6.dp.toPx(), center = pt)
          drawCircle(color = color, radius = 4.dp.toPx(), center = pt)
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 2.dp),
    ) {
      safeLabels.forEach { day ->
        Text(
          text = day,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun IosGroupedRow(
  icon: ImageVector,
  title: String,
  subtitle: String? = null,
  iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
  iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
  trailingBadge: String? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .bounceClick(scaleDown = 0.98f, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = iconContainerColor,
      modifier = Modifier.size(38.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (!trailingBadge.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
      ) {
        Text(
          text = trailingBadge,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
  }
}
