package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.ui.PreviewSizePreset
import com.example.widget.WidgetCanvasRenderer
import com.example.widget.WidgetPalettes
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun WidgetPreviewStage(
  config: WidgetConfig,
  weather: WeatherData?,
  isRefreshing: Boolean,
  isConfigureMode: Boolean,
  targetWidgetId: Int,
  selectedSizePreset: PreviewSizePreset?,
  previewWidthDp: Float,
  previewHeightDp: Float,
  wallpaperPresetId: String,
  customWallpaperUri: String?,
  isExpandedLayout: Boolean,
  onSelectSizePreset: (PreviewSizePreset) -> Unit,
  onCustomSizeChange: (Float, Float) -> Unit,
  onSelectWallpaper: (String) -> Unit,
  onPickWallpaper: () -> Unit,
  onRefresh: () -> Unit,
  onPrimaryAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val isBrightWallpaper = customWallpaperUri == null &&
    WallpaperPresets.firstOrNull { it.id == wallpaperPresetId }?.isBrightTop == true
  val chromeInk = if (isBrightWallpaper) Color(0xFF10202C) else Color(0xFFF3F8F7)
  val chromePillBg = if (isBrightWallpaper) Color(0xB8FFFFFF) else Color(0x66091210)
  val chromePillBorder = if (isBrightWallpaper) Color(0x3310202C) else Color(0x33FFFFFF)

  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      nowMillis = System.currentTimeMillis()
      delay(1000L)
    }
  }

  val isDarkWidget = WidgetPalettes.resolveIsDark(context, config.appearanceMode)
  val palette = remember(config.themePreset, isDarkWidget, context) {
    WidgetPalettes.resolve(context, config.themePreset, isDarkWidget)
  }

  var isDragging by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    WallpaperBackdrop(
      presetId = wallpaperPresetId,
      customUri = customWallpaperUri,
      modifier = Modifier.fillMaxSize(),
    )

    // Subtle top/bottom vignette for header & size-chip legibility over user photos
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              if (isBrightWallpaper) Color(0x28FFFFFF) else Color(0x66000000),
              Color.Transparent,
              Color.Transparent,
              if (isBrightWallpaper) Color(0x400E1B24) else Color(0x88000000),
            )
          )
        )
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(bottom = if (isExpandedLayout) 16.dp else 26.dp),
    ) {
      // Top floating bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color(palette.primary))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineSmall,
              color = chromeInk,
              maxLines = 1,
            )
            if (isConfigureMode) {
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                color = chromePillBg,
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, chromePillBorder),
              ) {
                Text(
                  text = stringResource(R.string.editing_widget_badge, targetWidgetId),
                  style = MaterialTheme.typography.labelSmall,
                  color = chromeInk.copy(alpha = 0.85f),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }
          val statusLine = formatStatusSubtitle(weather, isRefreshing, nowMillis)
          Text(
            text = statusLine,
            style = MaterialTheme.typography.bodySmall,
            color = chromeInk.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp, top = 1.dp),
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
          val spinAngle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
              animation = tween(900, easing = LinearEasing),
              repeatMode = RepeatMode.Restart,
            ),
            label = "spin_angle",
          )
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("refresh_weather_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.action_refresh),
              tint = chromeInk,
              modifier = Modifier
                .size(22.dp)
                .rotate(if (isRefreshing) spinAngle else 0f),
            )
          }

          Spacer(modifier = Modifier.width(4.dp))

          Button(
            onClick = onPrimaryAction,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(palette.primary),
              contentColor = Color(palette.onPrimary),
            ),
            modifier = Modifier.testTag(if (isConfigureMode) "apply_widget_button" else "add_widget_button"),
          ) {
            Icon(
              imageVector = if (isConfigureMode) Icons.Rounded.Check else Icons.Rounded.Add,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(
                if (isConfigureMode) R.string.action_done_widget else R.string.action_add_widget
              ),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
            )
          }
        }
      }

      // Centered interactive live widget frame
      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        val availW = maxWidth.value.coerceAtLeast(100f)
        val availH = maxHeight.value.coerceAtLeast(80f)
        val fitScale = min(1f, min((availW - 12f) / previewWidthDp, (availH - 12f) / previewHeightDp))
          .coerceAtLeast(0.35f)
        val visualW = previewWidthDp * fitScale
        val visualH = previewHeightDp * fitScale

        val currentW by rememberUpdatedState(previewWidthDp)
        val currentH by rememberUpdatedState(previewHeightDp)
        val currentScale by rememberUpdatedState(fitScale)
        var dragAccumW by remember { mutableFloatStateOf(previewWidthDp) }
        var dragAccumH by remember { mutableFloatStateOf(previewHeightDp) }

        val previewCd = stringResource(R.string.preview_widget_cd)
        val resizeCd = stringResource(R.string.preview_resize_cd)

        Box(
          modifier = Modifier
            .size(visualW.dp, visualH.dp)
            .semantics { contentDescription = previewCd }
            .testTag("live_widget_preview"),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            WidgetCanvasRenderer.drawWidget(
              canvas = drawContext.canvas.nativeCanvas,
              widthDp = previewWidthDp,
              heightDp = previewHeightDp,
              scaleX = size.width / previewWidthDp,
              scaleY = size.height / previewHeightDp,
              config = config,
              weather = weather,
              palette = palette,
              nowMillis = nowMillis,
              context = context,
            )
          }

          // Subtle active drag outline
          if (isDragging) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .border(
                  width = 1.5.dp,
                  color = Color(palette.primary).copy(alpha = 0.85f),
                  shape = RoundedCornerShape(min(config.cornerRadiusDp, min(previewWidthDp, previewHeightDp) * 0.48f).dp * fitScale),
                )
            )
          }

          // Draggable bottom-right corner handle (48dp touch target)
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .offset { IntOffset(with(density) { 16.dp.roundToPx() }, with(density) { 16.dp.roundToPx() }) }
              .size(48.dp)
              .semantics { contentDescription = resizeCd }
              .testTag("widget_resize_handle")
              .pointerInput(Unit) {
                detectDragGestures(
                  onDragStart = {
                    isDragging = true
                    dragAccumW = currentW
                    dragAccumH = currentH
                  },
                  onDragEnd = { isDragging = false },
                  onDragCancel = { isDragging = false },
                  onDrag = { change, dragAmount ->
                    change.consume()
                    val dxDp = dragAmount.x / density.density / currentScale
                    val dyDp = dragAmount.y / density.density / currentScale
                    // Multiply by 1.6 for symmetrical-feeling drag from centered widget
                    dragAccumW = (dragAccumW + dxDp * 1.6f).coerceIn(76f, 440f)
                    dragAccumH = (dragAccumH + dyDp * 1.6f).coerceIn(42f, 360f)
                    onCustomSizeChange(dragAccumW, dragAccumH)
                  },
                )
              },
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = CircleShape,
              color = Color(0xCC0D1715),
              border = androidx.compose.foundation.BorderStroke(
                width = 1.2.dp,
                color = if (isDragging) Color(palette.primary) else Color(0xAAFFFFFF),
              ),
              modifier = Modifier.size(24.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.OpenInFull,
                  contentDescription = null,
                  tint = if (isDragging) Color(palette.primary) else Color.White,
                  modifier = Modifier
                    .size(13.dp)
                    .rotate(90f),
                )
              }
            }
          }
        }

        // Dimensions badge pinned top-end of canvas area
        Surface(
          color = Color(0x990A1210),
          shape = CircleShape,
          border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (isDragging) Color(palette.primary).copy(alpha = 0.7f) else Color(0x2EFFFFFF),
          ),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 2.dp),
        ) {
          Text(
            text = "${previewWidthDp.roundToInt()} × ${previewHeightDp.roundToInt()} dp",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFF2F7F6),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      // Bottom size presets + wallpaper swatch strip
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PreviewSizePreset.entries.forEach { preset ->
          val selected = selectedSizePreset == preset
          Box(
            modifier = Modifier
              .height(48.dp)
              .widthIn(min = 48.dp)
              .clip(CircleShape)
              .clickable { onSelectSizePreset(preset) }
              .testTag("size_preset_${preset.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = CircleShape,
              color = if (selected) Color(palette.primary) else Color(0x8A0B1412),
              border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = if (selected) Color(palette.primary) else Color(0x36FFFFFF),
              ),
              modifier = Modifier.height(28.dp),
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = preset.label,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                  ),
                  color = if (selected) Color(palette.onPrimary) else Color(0xFFF2F7F6),
                )
              }
            }
          }
        }

        if (selectedSizePreset == null) {
          Box(
            modifier = Modifier
              .height(48.dp)
              .padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = CircleShape,
              color = Color(palette.primaryContainer),
              border = androidx.compose.foundation.BorderStroke(1.dp, Color(palette.primary)),
              modifier = Modifier.height(28.dp),
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = stringResource(R.string.preview_custom_size),
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(palette.onPrimaryContainer),
                )
              }
            }
          }
        }

        // Divider dot
        Box(
          modifier = Modifier
            .padding(horizontal = 6.dp)
            .size(width = 1.dp, height = 18.dp)
            .background(Color(0x4DFFFFFF))
        )

        WallpaperPresets.forEach { wp ->
          val active = customWallpaperUri == null && wallpaperPresetId == wp.id
          val cd = stringResource(R.string.preview_wallpaper_cd, wp.label)
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .clickable { onSelectWallpaper(wp.id) }
              .semantics { contentDescription = cd }
              .testTag("wallpaper_preset_${wp.id}"),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .size(if (active) 24.dp else 20.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(wp.swatchTop, wp.swatchBottom)))
                .border(
                  width = if (active) 2.2.dp else 1.2.dp,
                  color = if (active) Color(palette.primary) else Color(0xAAFFFFFF),
                  shape = CircleShape,
                )
            )
          }
        }

        IconButton(
          onClick = onPickWallpaper,
          modifier = Modifier.testTag("pick_wallpaper_button"),
        ) {
          Surface(
            shape = CircleShape,
            color = if (customWallpaperUri != null) Color(palette.primary) else Color(0x8A0B1412),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x44FFFFFF)),
            modifier = Modifier.size(28.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = stringResource(R.string.action_pick_wallpaper),
                tint = if (customWallpaperUri != null) Color(palette.onPrimary) else Color.White,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun formatStatusSubtitle(
  weather: WeatherData?,
  isRefreshing: Boolean,
  nowMillis: Long,
): String {
  if (isRefreshing) return stringResource(R.string.status_updating)
  if (weather == null) return stringResource(R.string.status_not_synced)
  val diffMin = ((nowMillis - weather.savedAtMillis) / 60_000L).coerceAtLeast(0L)
  val timePart = when {
    diffMin < 1L -> stringResource(R.string.status_just_now)
    diffMin < 60L -> stringResource(R.string.status_minutes_ago, diffMin)
    else -> stringResource(R.string.status_hours_ago, diffMin / 60L)
  }
  val city = weather.cityName?.takeIf { it.isNotBlank() }
  return if (city != null) "$city · $timePart" else timePart
}
