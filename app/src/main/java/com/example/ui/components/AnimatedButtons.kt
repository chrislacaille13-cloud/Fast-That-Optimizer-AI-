package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Smooth spring scale feedback on press so every interactive button feels unmistakably responsive. */
@Composable
fun Modifier.pressScale(
  interactionSource: MutableInteractionSource,
  pressedScale: Float = 0.94f,
): Modifier {
  if (com.example.ui.theme.LocalFastHomeMode.current) return this
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) pressedScale else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessHigh,
    ),
    label = "buttonPressScale",
  )
  return this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

@Composable
fun GuardButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: Shape = MaterialTheme.shapes.medium,
  colors: ButtonColors = ButtonDefaults.buttonColors(),
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  Button(
    onClick = onClick,
    enabled = enabled,
    shape = shape,
    colors = colors,
    contentPadding = contentPadding,
    interactionSource = interactionSource,
    modifier = modifier
      .heightIn(min = 48.dp)
      .pressScale(interactionSource),
    content = content,
  )
}

@Composable
fun GuardOutlinedButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: Shape = MaterialTheme.shapes.medium,
  border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
  colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
  contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = shape,
    border = border,
    colors = colors,
    contentPadding = contentPadding,
    interactionSource = interactionSource,
    modifier = modifier
      .heightIn(min = 48.dp)
      .pressScale(interactionSource),
    content = content,
  )
}

@Composable
fun GuardTextButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  colors: ButtonColors = ButtonDefaults.textButtonColors(),
  contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  TextButton(
    onClick = onClick,
    enabled = enabled,
    colors = colors,
    contentPadding = contentPadding,
    interactionSource = interactionSource,
    modifier = modifier
      .heightIn(min = 48.dp)
      .pressScale(interactionSource),
    content = content,
  )
}

@Composable
fun GuardIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
  content: @Composable () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  IconButton(
    onClick = onClick,
    enabled = enabled,
    colors = colors,
    interactionSource = interactionSource,
    modifier = modifier.pressScale(interactionSource, pressedScale = 0.88f),
    content = content,
  )
}

/** Single-line non-overlapping button label helper. */
@Composable
fun ButtonLabel(
  text: String,
  modifier: Modifier = Modifier,
  color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = color,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}
