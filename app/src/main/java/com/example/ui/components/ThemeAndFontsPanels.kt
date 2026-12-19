package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.firebase.CloudUiState
import com.example.firebase.SavedPreset
import com.example.model.AppearanceMode
import com.example.model.WidgetConfig
import com.example.model.WidgetFont
import com.example.model.WidgetThemePreset
import com.example.widget.WidgetPalettes
import com.example.widget.WidgetTypefaceCache
import kotlin.math.roundToInt

@Composable
fun ThemeTabPanel(
  config: WidgetConfig,
  presetsState: CloudUiState<List<SavedPreset>>,
  isSavingPreset: Boolean,
  onUpdate: ((WidgetConfig) -> WidgetConfig) -> Unit,
  onSavePreset: (String) -> Unit,
  onApplyPreset: (SavedPreset) -> Unit,
  onDeletePreset: (SavedPreset) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isDark = WidgetPalettes.resolveIsDark(context, config.appearanceMode)
  val presets = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) WidgetThemePreset.entries
    else WidgetThemePreset.entries.filter { it != WidgetThemePreset.DYNAMIC }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .navigationBarsPadding(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      SectionLabel(stringResource(R.string.section_appearance))
      Spacer(modifier = Modifier.height(8.dp))
      val options = listOf(
        Triple(AppearanceMode.AUTO, stringResource(R.string.mode_auto), Icons.Rounded.BrightnessAuto),
        Triple(AppearanceMode.DARK, stringResource(R.string.mode_dark), Icons.Rounded.DarkMode),
        Triple(AppearanceMode.LIGHT, stringResource(R.string.mode_light), Icons.Rounded.LightMode),
      )
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, label, icon) ->
          SegmentedButton(
            selected = config.appearanceMode == mode,
            onClick = { onUpdate { it.copy(appearanceMode = mode) } },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
            icon = {
              Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.testTag("appearance_${mode.id}"),
          ) {
            Text(text = label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_palette))
      Spacer(modifier = Modifier.height(8.dp))
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(presets, key = { it.id }) { preset ->
          val previewPalette = remember(preset, isDark) {
            WidgetPalettes.resolve(context, preset, isDark)
          }
          val selected = config.themePreset == preset
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
              width = if (selected) 2.dp else 1.dp,
              color = if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
              .width(108.dp)
              .clip(RoundedCornerShape(18.dp))
              .clickable { onUpdate { it.copy(themePreset = preset) } }
              .testTag("palette_${preset.id}"),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    Brush.linearGradient(
                      colors = listOf(
                        Color(previewPalette.surfaceContainerLow),
                        Color(previewPalette.primaryContainer),
                      )
                    )
                  )
                  .border(1.dp, Color(previewPalette.outlineVariant), RoundedCornerShape(12.dp))
                  .padding(8.dp),
              ) {
                Row(
                  modifier = Modifier.align(Alignment.BottomStart),
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(14.dp)
                      .clip(CircleShape)
                      .background(Color(previewPalette.primary))
                  )
                  Box(
                    modifier = Modifier
                      .size(14.dp)
                      .clip(CircleShape)
                      .background(Color(previewPalette.tertiary))
                  )
                  Box(
                    modifier = Modifier
                      .size(14.dp)
                      .clip(CircleShape)
                      .background(Color(previewPalette.onSurface).copy(alpha = 0.85f))
                  )
                }
                if (selected) {
                  Surface(
                    shape = CircleShape,
                    color = Color(previewPalette.primary),
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .size(18.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color(previewPalette.onPrimary),
                        modifier = Modifier.size(12.dp),
                      )
                    }
                  }
                } else if (preset == WidgetThemePreset.DYNAMIC) {
                  Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color(previewPalette.primary),
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .size(14.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(7.dp))
              Text(
                text = preset.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    item {
      SavedPresetsSection(
        presetsState = presetsState,
        isSavingPreset = isSavingPreset,
        onSavePreset = onSavePreset,
        onApplyPreset = onApplyPreset,
        onDeletePreset = onDeletePreset,
      )
    }

    item {
      SectionLabel(stringResource(R.string.section_glass))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        val displayedOpacity = config.effectiveOpacity(isDark)
        SliderRow(
          label = stringResource(R.string.label_bg_opacity),
          valueText = "${(displayedOpacity * 100f).roundToInt()}%",
          value = displayedOpacity,
          range = 0f..1f,
          testTag = "slider_bg_opacity",
          onValueChange = { v ->
            onUpdate { it.copy(backgroundOpacity = v, hasCustomOpacity = true) }
          },
        )
        CardDivider()
        SliderRow(
          label = stringResource(R.string.label_border_opacity),
          valueText = "${(config.borderOpacity * 100f).roundToInt()}%",
          value = config.borderOpacity,
          range = 0f..1f,
          testTag = "slider_border_opacity",
          onValueChange = { v -> onUpdate { it.copy(borderOpacity = v) } },
        )
        CardDivider()
        SliderRow(
          label = stringResource(R.string.label_corner_radius),
          valueText = "${config.cornerRadiusDp.roundToInt()} dp",
          value = config.cornerRadiusDp,
          range = 0f..40f,
          testTag = "slider_corner_radius",
          onValueChange = { v -> onUpdate { it.copy(cornerRadiusDp = v) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_ambient_glow),
          subtitle = stringResource(R.string.desc_ambient_glow),
          checked = config.ambientGlow,
          testTag = "toggle_ambient_glow",
          onCheckedChange = { c -> onUpdate { it.copy(ambientGlow = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_text_shadow),
          subtitle = stringResource(R.string.desc_text_shadow),
          checked = config.textShadow,
          testTag = "toggle_text_shadow",
          onCheckedChange = { c -> onUpdate { it.copy(textShadow = c) } },
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontsTabPanel(
  config: WidgetConfig,
  onUpdate: ((WidgetConfig) -> WidgetConfig) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .navigationBarsPadding(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      SectionLabel(stringResource(R.string.section_clock_font))
      Spacer(modifier = Modifier.height(8.dp))
      val rows = WidgetFont.entries.chunked(3)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowFonts ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowFonts.forEach { font ->
              val selected = config.clockFont == font
              val family = remember(font) { WidgetTypefaceCache.composeFamily(font) }
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { onUpdate { it.copy(clockFont = font) } }
                  .testTag("clock_font_${font.id}"),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                      text = "09:",
                      fontFamily = family,
                      fontWeight = FontWeight(font.defaultWeight),
                      fontSize = (22f * font.clockScaleBoost.coerceIn(0.92f, 1.12f)).sp,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                    )
                    Text(
                      text = "41",
                      fontFamily = family,
                      fontWeight = FontWeight(font.defaultWeight),
                      fontSize = (22f * font.clockScaleBoost.coerceIn(0.92f, 1.12f)).sp,
                      color = if (config.twoToneClock) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                    )
                  }
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = font.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = font.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                  )
                }
              }
            }
            repeat(3 - rowFonts.size) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_body_font))
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        WidgetFont.bodyFonts.forEach { font ->
          val selected = config.bodyFont == font
          val family = remember(font) { WidgetTypefaceCache.composeFamily(font) }
          FilterChip(
            selected = selected,
            onClick = { onUpdate { it.copy(bodyFont = font) } },
            label = {
              Text(
                text = font.displayName,
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
              )
            },
            leadingIcon = if (selected) {
              { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
            } else null,
            modifier = Modifier.testTag("body_font_${font.id}"),
          )
        }
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_clock_style))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        SliderRow(
          label = stringResource(R.string.label_clock_scale),
          valueText = "${(config.clockScale * 100f).roundToInt()}%",
          value = config.clockScale,
          range = 0.75f..1.35f,
          testTag = "slider_clock_scale",
          onValueChange = { v -> onUpdate { it.copy(clockScale = v) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_two_tone_clock),
          subtitle = stringResource(R.string.desc_two_tone_clock),
          checked = config.twoToneClock,
          testTag = "toggle_two_tone_clock",
          onCheckedChange = { c -> onUpdate { it.copy(twoToneClock = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_use_24h),
          subtitle = stringResource(R.string.desc_use_24h),
          checked = config.use24Hour,
          testTag = "toggle_use_24h",
          onCheckedChange = { c -> onUpdate { it.copy(use24Hour = c) } },
        )
      }
    }
  }
}

@Composable
internal fun SectionLabel(text: String) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.titleSmall.copy(
      letterSpacing = 1.1.sp,
      fontSize = 11.5.sp,
    ),
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
internal fun StudioCard(content: @Composable () -> Unit) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      content()
    }
  }
}

@Composable
internal fun CardDivider() {
  HorizontalDivider(
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    modifier = Modifier.padding(horizontal = 16.dp),
  )
}

@Composable
internal fun SliderRow(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  testTag: String,
  onValueChange: (Float) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
      ) {
        Text(
          text = valueText,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
      }
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier
        .fillMaxWidth()
        .testTag(testTag),
    )
  }
}

@Composable
internal fun ToggleRow(
  title: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
  subtitle: String? = null,
  icon: ImageVector? = null,
  enabled: Boolean = true,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clickable(enabled = enabled) { onCheckedChange(!checked) }
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = if (enabled) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
        )
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
    )
  }
}
