package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackgroundStyle
import com.example.data.CardBorderStyle
import com.example.data.CornerRadiusStyle
import com.example.data.FontScalePreset
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.ui.theme.AccentPresetSwatches
import com.example.ui.theme.BackgroundPresetSwatches
import com.example.ui.theme.CuratedThemePresets
import com.example.ui.theme.FullThemePreset
import com.example.ui.theme.LocalIntegrityColors
import com.example.ui.theme.LocalThemeAtmosphere
import com.example.ui.theme.contrastOnColor
import com.example.ui.theme.toArgbLong
import kotlin.math.roundToInt

private enum class ThemeColorTarget(val label: String) {
  ACCENT("Accent"),
  SECONDARY("Secondary"),
  BACKGROUND("Background"),
  SURFACE("Cards / Surface"),
  GRADIENT_END("Gradient End"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioSection(
  settings: UserSettings,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetCustomAccent: (Long?) -> Unit,
  onSetCustomSecondary: (Long?) -> Unit,
  onSetCustomBackground: (Long?) -> Unit,
  onSetCustomSurface: (Long?) -> Unit,
  onSetCustomGradientEnd: (Long?) -> Unit,
  onSetBackgroundStyle: (BackgroundStyle) -> Unit,
  onSetCornerRadiusStyle: (CornerRadiusStyle) -> Unit,
  onSetCardBorderStyle: (CardBorderStyle) -> Unit,
  onSetSurfaceOpacity: (Float) -> Unit,
  onSetFontScalePreset: (FontScalePreset) -> Unit,
  onSetUiScale: (Float) -> Unit = {},
  onSetUseMonospaceHeaders: (Boolean) -> Unit,
  onApplyPreset: (FullThemePreset) -> Unit,
  onResetAllTheme: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val atmo = LocalThemeAtmosphere.current
  var activeColorTarget by remember { mutableStateOf(ThemeColorTarget.ACCENT) }

  val targetColor: Color = when (activeColorTarget) {
    ThemeColorTarget.ACCENT -> settings.customAccentArgb?.let { Color(it.toInt()) } ?: MaterialTheme.colorScheme.primary
    ThemeColorTarget.SECONDARY -> settings.customSecondaryArgb?.let { Color(it.toInt()) } ?: MaterialTheme.colorScheme.secondary
    ThemeColorTarget.BACKGROUND -> settings.customBackgroundArgb?.let { Color(it.toInt()) } ?: MaterialTheme.colorScheme.background
    ThemeColorTarget.SURFACE -> settings.customSurfaceArgb?.let { Color(it.toInt()) } ?: MaterialTheme.colorScheme.surfaceContainer
    ThemeColorTarget.GRADIENT_END -> settings.customGradientEndArgb?.let { Color(it.toInt()) } ?: atmo.gradientEnd
  }

  val targetHasOverride = when (activeColorTarget) {
    ThemeColorTarget.ACCENT -> settings.customAccentArgb != null
    ThemeColorTarget.SECONDARY -> settings.customSecondaryArgb != null
    ThemeColorTarget.BACKGROUND -> settings.customBackgroundArgb != null
    ThemeColorTarget.SURFACE -> settings.customSurfaceArgb != null
    ThemeColorTarget.GRADIENT_END -> settings.customGradientEndArgb != null
  }

  val setTargetColor: (Long?) -> Unit = { argb ->
    when (activeColorTarget) {
      ThemeColorTarget.ACCENT -> onSetCustomAccent(argb)
      ThemeColorTarget.SECONDARY -> onSetCustomSecondary(argb)
      ThemeColorTarget.BACKGROUND -> onSetCustomBackground(argb)
      ThemeColorTarget.SURFACE -> onSetCustomSurface(argb)
      ThemeColorTarget.GRADIENT_END -> onSetCustomGradientEnd(argb)
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    // 1. Live Interactive Theme Preview
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.extraLarge,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(40.dp)
                .background(
                  Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary),
                  ),
                  MaterialTheme.shapes.medium,
                ),
            ) {
              Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = contrastOnColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "LIVE THEME STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "${settings.themeMode.label} • ${settings.backgroundStyle.label} • ${settings.cornerRadiusStyle.label}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (settings.hasAnyCustomTheme || settings.themeMode != ThemeMode.DARK) {
            GuardTextButton(
              onClick = onResetAllTheme,
              modifier = Modifier.testTag("reset_all_theme_button"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              ButtonLabel("Reset All")
            }
          }
        }

        // Live preview card inside the preview showing BG -> Surface -> Accent -> Secondary
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
              Brush.linearGradient(
                listOf(MaterialTheme.colorScheme.background, atmo.gradientEnd),
              ),
            )
            .border(1.dp, palette.cardBorder, MaterialTheme.shapes.large)
            .padding(12.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Sample Card Surface",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                  color = MaterialTheme.colorScheme.secondaryContainer,
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(
                    text = "Secondary",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GuardButton(
                  onClick = {},
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  ButtonLabel("Primary")
                }
                GuardOutlinedButton(
                  onClick = {},
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  ButtonLabel("Outline", color = MaterialTheme.colorScheme.primary)
                }
              }
            }
          }
        }
      }
    }

    // 2. One-Tap Full Theme Packs
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(
            text = "Curated Theme Packs",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CuratedThemePresets.forEach { preset ->
            Surface(
              color = preset.surface,
              shape = MaterialTheme.shapes.medium,
              border = BorderStroke(1.5.dp, preset.accent.copy(alpha = 0.6f)),
              modifier = Modifier
                .width(156.dp)
                .clickable { onApplyPreset(preset) }
                .testTag("theme_preset_${preset.id}"),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier = Modifier
                      .size(16.dp)
                      .clip(CircleShape)
                      .background(preset.accent),
                  )
                  Box(
                    modifier = Modifier
                      .size(16.dp)
                      .clip(CircleShape)
                      .background(preset.secondary),
                  )
                  Box(
                    modifier = Modifier
                      .size(16.dp)
                      .clip(CircleShape)
                      .background(preset.background)
                      .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                  )
                }
                Text(
                  text = preset.name,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (preset.mode == ThemeMode.LIGHT) Color(0xFF0F172A) else Color(0xFFEAF1F8),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = preset.subtitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (preset.mode == ThemeMode.LIGHT) Color(0xFF475569) else Color(0xFF94A3B8),
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }

    // 3. Base Mode & Multi-Target Color Studio (Accent, Secondary, Background, Surface, Gradient)
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Base Brightness Mode",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ThemeMode.entries.forEach { mode ->
            val icon = when (mode) {
              ThemeMode.SYSTEM -> Icons.Filled.SettingsBrightness
              ThemeMode.DARK -> Icons.Filled.DarkMode
              ThemeMode.LIGHT -> Icons.Filled.LightMode
              ThemeMode.AMOLED -> Icons.Filled.Contrast
            }
            FilterChip(
              selected = settings.themeMode == mode,
              onClick = { onSetThemeMode(mode) },
              leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(mode.label, maxLines = 1, softWrap = false) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
            )
          }
        }

        HorizontalDivider(color = palette.cardBorder)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Full Color Customizer",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Pick any target layer below, then choose a swatch, drag the spectrum, or type #HEX",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (targetHasOverride) {
            GuardTextButton(
              onClick = { setTargetColor(null) },
              modifier = Modifier.testTag("theme_reset_target_color"),
            ) {
              ButtonLabel("Reset ${activeColorTarget.label}")
            }
          }
        }

        // Target Selector Chips
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ThemeColorTarget.entries.forEach { target ->
            val selected = activeColorTarget == target
            FilterChip(
              selected = selected,
              onClick = { activeColorTarget = target },
              label = { Text(target.label, maxLines = 1, softWrap = false) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("theme_target_${target.name.lowercase()}"),
            )
          }
        }

        // Swatches tailored to Accent/Secondary vs Background/Surface
        val swatches = if (activeColorTarget == ThemeColorTarget.BACKGROUND || activeColorTarget == ThemeColorTarget.SURFACE) {
          BackgroundPresetSwatches
        } else {
          AccentPresetSwatches
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          swatches.forEach { (name, color) ->
            val isSelected = targetColor.toArgb() == color.toArgb()
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(42.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                  width = if (isSelected) 3.dp else 1.dp,
                  color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                  shape = CircleShape,
                )
                .clickable { setTargetColor(color.toArgbLong()) }
                .testTag("theme_swatch_${name.lowercase().replace(' ', '_')}"),
            ) {
              if (isSelected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "$name selected",
                  tint = contrastOnColor(color),
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        // Live 2D HSV Picker + Hex Input for the currently selected target layer
        CustomColorPicker(
          currentColor = targetColor,
          onColorSelected = { color ->
            setTargetColor(color.toArgbLong())
          },
        )
      }
    }

    // 4. Background Pattern, Corners, Borders, Opacity & Typography
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Filled.Gradient, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(
            text = "Background Style",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          BackgroundStyle.entries.forEach { style ->
            FilterChip(
              selected = settings.backgroundStyle == style,
              onClick = { onSetBackgroundStyle(style) },
              label = { Text(style.label, maxLines = 1, softWrap = false) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("theme_bg_style_${style.name.lowercase()}"),
            )
          }
        }

        HorizontalDivider(color = palette.cardBorder)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Filled.RoundedCorner, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(
            text = "Corner Roundness",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CornerRadiusStyle.entries.forEach { style ->
            FilterChip(
              selected = settings.cornerRadiusStyle == style,
              onClick = { onSetCornerRadiusStyle(style) },
              label = { Text("${style.label} (${style.mediumDp}dp)", maxLines = 1, softWrap = false) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("theme_corner_${style.name.lowercase()}"),
            )
          }
        }

        Text(
          text = "Card Border Style",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CardBorderStyle.entries.forEach { style ->
            FilterChip(
              selected = settings.cardBorderStyle == style,
              onClick = { onSetCardBorderStyle(style) },
              label = { Text(style.label, maxLines = 1, softWrap = false) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("theme_border_${style.name.lowercase()}"),
            )
          }
        }

        HorizontalDivider(color = palette.cardBorder)

        // Surface Opacity / Glass Translucency Slider
        Column {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              text = "Card Surface Opacity (Glass Effect)",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${(settings.surfaceOpacity * 100f).roundToInt()}%",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = settings.surfaceOpacity,
            onValueChange = onSetSurfaceOpacity,
            valueRange = 0.65f..1.0f,
            colors = SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag("theme_surface_opacity_slider"),
          )
        }

        Text(
          text = "Text Size",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FontScalePreset.entries.forEach { preset ->
            FilterChip(
              selected = settings.fontScalePreset == preset,
              onClick = { onSetFontScalePreset(preset) },
              label = { Text(preset.label, maxLines = 1, softWrap = false) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier
                .weight(1f)
                .testTag("theme_font_${preset.name.lowercase()}"),
            )
          }
        }

        HorizontalDivider(color = palette.cardBorder)

        // Full UI Density & Scaling (Scales whole app UI: buttons, cards, padding, icons & text)
        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Full UI Density & Scale",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Scale the whole interface (buttons, cards, icons, padding & layouts)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = MaterialTheme.shapes.small,
            ) {
              Text(
                text = "${(settings.uiScale * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val presets = listOf(
              Triple("Compact", 0.85f, "theme_ui_scale_compact"),
              Triple("Standard", 1.0f, "theme_ui_scale_standard"),
              Triple("Spacious", 1.15f, "theme_ui_scale_spacious"),
            )
            presets.forEach { (label, scale, tag) ->
              val isSelected = kotlin.math.abs(settings.uiScale - scale) < 0.03f
              FilterChip(
                selected = isSelected,
                onClick = { onSetUiScale(scale) },
                label = { Text(label, maxLines = 1, softWrap = false) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier
                  .weight(1f)
                  .testTag(tag),
              )
            }
          }
          Spacer(Modifier.height(6.dp))
          Slider(
            value = settings.uiScale,
            onValueChange = onSetUiScale,
            valueRange = 0.75f..1.30f,
            steps = 10,
            colors = SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag("theme_ui_scale_slider"),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSetUseMonospaceHeaders(!settings.useMonospaceHeaders) }
            .padding(vertical = 4.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Monospace Tech Headers",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Use JetBrains Mono for section titles and screen headers",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.width(12.dp))
          Switch(
            checked = settings.useMonospaceHeaders,
            onCheckedChange = onSetUseMonospaceHeaders,
            modifier = Modifier.testTag("theme_mono_headers_switch"),
          )
        }
      }
    }
  }
}
