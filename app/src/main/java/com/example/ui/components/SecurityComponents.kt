package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.CheckStatus
import com.example.core.model.OverallVerdict
import com.example.data.SavedScanSummary
import com.example.ui.theme.LocalIntegrityColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun statusColor(status: CheckStatus): Color {
  val palette = LocalIntegrityColors.current
  return when (status) {
    CheckStatus.PASS -> palette.pass
    CheckStatus.WARN -> palette.warn
    CheckStatus.FAIL -> palette.fail
    CheckStatus.INFO -> palette.info
  }
}

@Composable
fun statusContainerColor(status: CheckStatus): Color {
  val palette = LocalIntegrityColors.current
  return when (status) {
    CheckStatus.PASS -> palette.passContainer
    CheckStatus.WARN -> palette.warnContainer
    CheckStatus.FAIL -> palette.failContainer
    CheckStatus.INFO -> palette.infoContainer
  }
}

@Composable
fun statusOnContainerColor(status: CheckStatus): Color {
  val palette = LocalIntegrityColors.current
  return when (status) {
    CheckStatus.PASS -> palette.onPassContainer
    CheckStatus.WARN -> palette.onWarnContainer
    CheckStatus.FAIL -> palette.onFailContainer
    CheckStatus.INFO -> palette.onInfoContainer
  }
}

@Composable
fun verdictColor(verdict: OverallVerdict?): Color {
  val palette = LocalIntegrityColors.current
  return when (verdict) {
    OverallVerdict.VERIFIED -> palette.pass
    OverallVerdict.CAUTION -> palette.warn
    OverallVerdict.COMPROMISED -> palette.fail
    null -> palette.info
  }
}

@Composable
fun StatusPill(
  status: CheckStatus,
  modifier: Modifier = Modifier,
) {
  val bg = statusContainerColor(status)
  val fg = statusOnContainerColor(status)
  val accent = statusColor(status)
  val icon = when (status) {
    CheckStatus.PASS -> Icons.Filled.VerifiedUser
    CheckStatus.WARN -> Icons.Outlined.WarningAmber
    CheckStatus.FAIL -> Icons.Outlined.ErrorOutline
    CheckStatus.INFO -> Icons.Outlined.Info
  }

  Surface(
    color = bg,
    shape = RoundedCornerShape(999.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(12.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
fun IntegrityGaugeRing(
  score: Int?,
  verdict: OverallVerdict?,
  isScanning: Boolean,
  progressFraction: Float,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  val targetColor = if (isScanning) palette.info else verdictColor(verdict)
  val animatedAccent by animateColorAsState(
    targetValue = targetColor,
    animationSpec = tween(durationMillis = 450),
    label = "gaugeAccent",
  )

  val targetSweep = when {
    isScanning -> (progressFraction.coerceIn(0.08f, 1f)) * 270f
    score != null -> (score.coerceIn(0, 100) / 100f) * 270f
    else -> 0f
  }
  val animatedSweep by animateFloatAsState(
    targetValue = targetSweep,
    animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
    label = "gaugeSweep",
  )

  val infinite = rememberInfiniteTransition(label = "radarPulse")
  val radarAngle by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1600, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "radarAngle",
  )
  val pulseAlpha by infinite.animateFloat(
    initialValue = 0.14f,
    targetValue = 0.34f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulseAlpha",
  )

  val a11yDesc = when {
    isScanning -> "Scanning device integrity, ${(progressFraction * 100).toInt()} percent complete"
    score != null -> "Integrity trust score $score out of 100, verdict ${verdict?.name ?: "unknown"}"
    else -> "Ready to scan device integrity"
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(224.dp)
      .semantics { contentDescription = a11yDesc },
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokeWidth = 14.dp.toPx()
      val outerInset = strokeWidth / 2f + 14.dp.toPx()
      val arcSize = Size(size.width - outerInset * 2f, size.height - outerInset * 2f)
      val topLeft = Offset(outerInset, outerInset)
      val center = Offset(size.width / 2f, size.height / 2f)
      val tickRadiusOuter = size.minDimension / 2f - 2.dp.toPx()
      val tickRadiusInner = tickRadiusOuter - 7.dp.toPx()

      // Soft ambient glow halo behind score
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            animatedAccent.copy(alpha = if (isScanning) pulseAlpha else 0.16f),
            Color.Transparent,
          ),
          center = center,
          radius = size.minDimension / 2f,
        ),
        radius = size.minDimension / 2f,
        center = center,
      )

      // Precision radial tick marks across 270 deg dial
      val tickCount = 44
      for (i in 0..tickCount) {
        val deg = 135f + (270f * i / tickCount)
        val rad = deg * PI / 180.0
        val isMajor = i % 11 == 0
        val inner = if (isMajor) tickRadiusInner - 3.dp.toPx() else tickRadiusInner
        val progressAtTick = i.toFloat() / tickCount
        val activeThreshold = if (isScanning) progressFraction else (score ?: 0) / 100f
        val tickColor = if (progressAtTick <= activeThreshold) {
          animatedAccent.copy(alpha = if (isMajor) 0.9f else 0.55f)
        } else {
          palette.gaugeTrack
        }
        drawLine(
          color = tickColor,
          start = Offset(
            x = center.x + (cos(rad) * inner).toFloat(),
            y = center.y + (sin(rad) * inner).toFloat(),
          ),
          end = Offset(
            x = center.x + (cos(rad) * tickRadiusOuter).toFloat(),
            y = center.y + (sin(rad) * tickRadiusOuter).toFloat(),
          ),
          strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }

      // Base track arc
      drawArc(
        color = palette.gaugeTrack,
        startAngle = 135f,
        sweepAngle = 270f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )

      // Active value arc
      if (animatedSweep > 0f) {
        drawArc(
          brush = Brush.sweepGradient(
            colorStops = arrayOf(
              0.0f to animatedAccent.copy(alpha = 0.65f),
              0.5f to animatedAccent,
              1.0f to animatedAccent,
            ),
            center = center,
          ),
          startAngle = 135f,
          sweepAngle = animatedSweep,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
      }

      // Radar rotating scanner arc while actively probing
      if (isScanning) {
        rotate(degrees = radarAngle, pivot = center) {
          drawArc(
            color = palette.info.copy(alpha = 0.7f),
            startAngle = 0f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = Offset(outerInset + 16.dp.toPx(), outerInset + 16.dp.toPx()),
            size = Size(arcSize.width - 32.dp.toPx(), arcSize.height - 32.dp.toPx()),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
          )
        }
      }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      if (isScanning) {
        Text(
          text = "${(progressFraction * 100).toInt()}%",
          style = MaterialTheme.typography.displayLarge,
          color = animatedAccent,
        )
        Text(
          text = "AUDITING",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Text(
          text = score?.toString() ?: "--",
          style = MaterialTheme.typography.displayLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "TRUST / 100",
          style = MaterialTheme.typography.labelMedium,
          color = animatedAccent,
        )
      }
    }
  }
}

@Composable
fun ScoreSparklineChart(
  scansChronological: List<SavedScanSummary>,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  val lineColor = when (scansChronological.lastOrNull()?.verdict) {
    OverallVerdict.VERIFIED -> palette.pass
    OverallVerdict.CAUTION -> palette.warn
    OverallVerdict.COMPROMISED -> palette.fail
    null -> palette.info
  }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(110.dp),
  ) {
    if (scansChronological.isEmpty()) return@Canvas
    val padX = 12.dp.toPx()
    val padY = 14.dp.toPx()
    val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
    val chartH = (size.height - padY * 2f).coerceAtLeast(1f)

    // Subtle horizontal reference grid lines (0, 50, 100)
    listOf(0f, 0.5f, 1f).forEach { level ->
      val y = padY + chartH * (1f - level)
      drawLine(
        color = palette.gaugeTrack,
        start = Offset(padX, y),
        end = Offset(size.width - padX, y),
        strokeWidth = 1.dp.toPx(),
      )
    }

    val points = scansChronological.mapIndexed { idx, scan ->
      val x = if (scansChronological.size == 1) {
        size.width / 2f
      } else {
        padX + chartW * idx / (scansChronological.size - 1).toFloat()
      }
      val y = padY + chartH * (1f - scan.score.coerceIn(0, 100) / 100f)
      Offset(x, y)
    }

    if (points.size >= 2) {
      val fillPath = Path().apply {
        moveTo(points.first().x, padY + chartH)
        points.forEach { lineTo(it.x, it.y) }
        lineTo(points.last().x, padY + chartH)
        close()
      }
      drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
          colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
          startY = padY,
          endY = padY + chartH,
        ),
      )

      val strokePath = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
          lineTo(points[i].x, points[i].y)
        }
      }
      drawPath(
        path = strokePath,
        color = lineColor,
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    points.forEachIndexed { idx, pt ->
      val isLast = idx == points.lastIndex
      drawCircle(
        color = lineColor,
        radius = if (isLast) 5.dp.toPx() else 3.dp.toPx(),
        center = pt,
      )
      if (isLast) {
        drawCircle(
          color = lineColor.copy(alpha = 0.25f),
          radius = 10.dp.toPx(),
          center = pt,
        )
      }
    }
  }
}

@Composable
fun SectionHeader(
  eyebrow: String,
  title: String,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Bottom,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = eyebrow.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }
    if (trailing != null) {
      trailing()
    }
  }
}

@Composable
fun RescanPromptBanner(
  onRescan: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = palette.infoContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, palette.info.copy(alpha = 0.4f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(34.dp)
          .background(palette.info.copy(alpha = 0.16f), CircleShape),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = null,
          tint = palette.info,
          modifier = Modifier.size(18.dp),
        )
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.rescan_prompt_title),
          style = MaterialTheme.typography.titleSmall,
          color = palette.onInfoContainer,
        )
        Text(
          text = stringResource(R.string.rescan_prompt_body),
          style = MaterialTheme.typography.bodySmall,
          color = palette.onInfoContainer.copy(alpha = 0.85f),
        )
      }
      GuardTextButton(
        onClick = onRescan,
        colors = ButtonDefaults.textButtonColors(contentColor = palette.info),
        modifier = Modifier.testTag("banner_rescan_button"),
      ) {
        ButtonLabel("Re-Verify", color = palette.info)
      }
      GuardIconButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("banner_dismiss_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Dismiss prompt",
          tint = palette.onInfoContainer,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}
