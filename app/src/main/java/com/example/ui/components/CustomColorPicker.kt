package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalIntegrityColors
import kotlin.math.roundToInt

fun colorToHex(color: Color): String {
  val rgb = color.toArgb() and 0xFFFFFF
  return String.format("#%06X", rgb)
}

fun parseHexColor(input: String): Color? {
  val cleaned = input.trim().removePrefix("#")
  if (cleaned.length != 6) return null
  val parsed = cleaned.toLongOrNull(16) ?: return null
  return Color((0xFF000000L or parsed).toInt())
}

@Composable
fun CustomColorPicker(
  currentColor: Color,
  onColorSelected: (Color) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  val initialHsv = remember(currentColor.toArgb()) {
    FloatArray(3).also { AndroidColor.colorToHSV(currentColor.toArgb(), it) }
  }
  var hue by remember { mutableFloatStateOf(initialHsv[0]) }
  var sat by remember { mutableFloatStateOf(initialHsv[1]) }
  var value by remember { mutableFloatStateOf(initialHsv[2]) }
  var hexText by remember { mutableStateOf(colorToHex(currentColor)) }
  var hexError by remember { mutableStateOf(false) }

  val liveColor = remember(hue, sat, value) {
    Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
  }

  LaunchedEffect(currentColor) {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(currentColor.toArgb(), hsv)
    hue = hsv[0]
    sat = hsv[1]
    value = hsv[2]
    hexText = colorToHex(currentColor)
    hexError = false
  }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    // 2D Saturation / Value Canvas Pad
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(176.dp)
        .clip(RoundedCornerShape(14.dp))
        .border(1.dp, palette.cardBorder, RoundedCornerShape(14.dp))
        .pointerInput(hue) {
          detectTapGestures { offset ->
            val newSat = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
            val newVal = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
            sat = newSat
            value = newVal
            val c = Color(AndroidColor.HSVToColor(floatArrayOf(hue, newSat, newVal)))
            hexText = colorToHex(c)
            hexError = false
            onColorSelected(c)
          }
        }
        .pointerInput(hue) {
          detectDragGestures { change, _ ->
            change.consume()
            val newSat = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
            val newVal = (1f - change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
            sat = newSat
            value = newVal
            val c = Color(AndroidColor.HSVToColor(floatArrayOf(hue, newSat, newVal)))
            hexText = colorToHex(c)
            hexError = false
            onColorSelected(c)
          }
        }
        .testTag("custom_color_sv_pad"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val pureHueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
          cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
        )
        drawRoundRect(
          brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
          cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
        )
        val px = sat * size.width
        val py = (1f - value) * size.height
        drawCircle(
          color = Color.Black.copy(alpha = 0.5f),
          radius = 12.dp.toPx(),
          center = Offset(px, py),
          style = Stroke(width = 3.dp.toPx()),
        )
        drawCircle(
          color = Color.White,
          radius = 10.dp.toPx(),
          center = Offset(px, py),
          style = Stroke(width = 2.5.dp.toPx()),
        )
        drawCircle(
          color = liveColor,
          radius = 8.dp.toPx(),
          center = Offset(px, py),
        )
      }
    }

    // Hue Rainbow Bar + Slider
    Column {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "HUE SPECTRUM",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${hue.roundToInt()}°",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(CircleShape)
            .background(
              Brush.horizontalGradient(
                colors = listOf(
                  Color(0xFFFF0000),
                  Color(0xFFFFFF00),
                  Color(0xFF00FF00),
                  Color(0xFF00FFFF),
                  Color(0xFF0000FF),
                  Color(0xFFFF00FF),
                  Color(0xFFFF0000),
                )
              )
            )
        )
        Slider(
          value = hue,
          onValueChange = { newHue ->
            hue = newHue
            val c = Color(AndroidColor.HSVToColor(floatArrayOf(newHue, sat, value)))
            hexText = colorToHex(c)
            hexError = false
            onColorSelected(c)
          },
          valueRange = 0f..360f,
          colors = SliderDefaults.colors(
            thumbColor = liveColor,
            activeTrackColor = Color.Transparent,
            inactiveTrackColor = Color.Transparent,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_color_hue_slider"),
        )
      }
    }

    // Preview Swatch + Hex Code Input + Apply Button
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Surface(
        color = liveColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.5f)),
        modifier = Modifier.size(48.dp),
      ) {}
      OutlinedTextField(
        value = hexText,
        onValueChange = { raw ->
          val cleaned = raw.uppercase().take(7)
          hexText = cleaned
          hexError = false
        },
        label = { Text("Hex") },
        placeholder = { Text("#00E59B") },
        singleLine = true,
        isError = hexError,
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier
          .weight(1f)
          .testTag("custom_color_hex_input"),
      )
      GuardButton(
        onClick = {
          val parsed = parseHexColor(hexText)
          if (parsed != null) {
            hexError = false
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(parsed.toArgb(), hsv)
            hue = hsv[0]
            sat = hsv[1]
            value = hsv[2]
            onColorSelected(parsed)
          } else {
            hexError = true
          }
        },
        modifier = Modifier
          .height(50.dp)
          .testTag("apply_hex_color_button"),
      ) {
        ButtonLabel("Apply")
      }
    }
    if (hexError) {
      Text(
        text = "Enter a valid 6-digit hex color (for example #38BDF8 or #FF5A70).",
        style = MaterialTheme.typography.bodySmall,
        color = palette.fail,
      )
    }
  }
}
