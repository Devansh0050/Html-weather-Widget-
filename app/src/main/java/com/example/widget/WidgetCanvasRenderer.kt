package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.example.model.LocationMode
import com.example.model.TimeFormatUtils
import com.example.model.WeatherData
import com.example.model.WeatherIconKind
import com.example.model.WidgetConfig
import com.example.model.WmoWeatherMapper
import com.example.model.ZonedClockParts
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ClockOverlaySpec(
  val visible: Boolean,
  val slotPadLeftDp: Float,
  val slotPadTopDp: Float,
  val slotPadRightDp: Float,
  val slotPadBottomDp: Float,
  val clockSizeDp: Float,
  val periodSizeDp: Float,
  val metaSizeDp: Float,
  val colonMarginDp: Float,
  val colonLiftDp: Float,
  val periodGapDp: Float,
  val periodLiftDp: Float,
  val metaGapDp: Float,
  val showPeriod: Boolean,
  val showWeekday: Boolean,
  val showDate: Boolean,
  val use24Hour: Boolean,
  val hourColor: Int,
  val colonColor: Int,
  val minuteColor: Int,
  val periodColor: Int,
  val metaColor: Int,
  val timeZoneId: String?,
)

data class RenderedWidgetResult(
  val bitmap: Bitmap,
  val clockSpec: ClockOverlaySpec?,
)

object WidgetCanvasRenderer {
  private const val MAX_BITMAP_PIXELS = 780_000f
  private const val MAX_BITMAP_SIDE = 1280

  private data class RenderStrings(
    val temp: String,
    val condition: String,
    val high: String,
    val low: String,
    val aqiValue: String?,
    val aqiInt: Int?,
    val city: String?,
    val iconKind: WeatherIconKind,
    val sunriseLabel: String,
    val sunsetLabel: String,
    val sunriseMin: Int,
    val sunsetMin: Int,
    val parts: ZonedClockParts,
    val isNight: Boolean,
    val dayPct: Float,
  )

  private enum class LayoutMode {
    MICRO,
    ULTRA_SHORT,
    COMPACT_BANNER,
    NARROW_TALL,
    STANDARD_FULL,
  }

  fun renderBitmap(
    context: Context,
    widthDp: Float,
    heightDp: Float,
    config: WidgetConfig,
    weather: WeatherData?,
    nowMillis: Long = System.currentTimeMillis(),
  ): Bitmap = renderInternal(
    context = context,
    widthDp = widthDp,
    heightDp = heightDp,
    config = config,
    weather = weather,
    nowMillis = nowMillis,
    drawClockText = true,
  ).bitmap

  fun renderWidget(
    context: Context,
    widthDp: Float,
    heightDp: Float,
    config: WidgetConfig,
    weather: WeatherData?,
    nowMillis: Long = System.currentTimeMillis(),
  ): RenderedWidgetResult = renderInternal(
    context = context,
    widthDp = widthDp,
    heightDp = heightDp,
    config = config,
    weather = weather,
    nowMillis = nowMillis,
    drawClockText = false,
  )

  private fun renderInternal(
    context: Context,
    widthDp: Float,
    heightDp: Float,
    config: WidgetConfig,
    weather: WeatherData?,
    nowMillis: Long,
    drawClockText: Boolean,
  ): RenderedWidgetResult {
    val safeW = widthDp.coerceAtLeast(64f)
    val safeH = heightDp.coerceAtLeast(36f)
    val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.0f)

    var pxW = safeW * density
    var pxH = safeH * density
    val pixels = pxW * pxH
    var scale = density
    if (pixels > MAX_BITMAP_PIXELS) {
      scale *= sqrt(MAX_BITMAP_PIXELS / pixels)
      pxW = safeW * scale
      pxH = safeH * scale
    }
    if (pxW > MAX_BITMAP_SIDE || pxH > MAX_BITMAP_SIDE) {
      val shrink = min(MAX_BITMAP_SIDE / pxW, MAX_BITMAP_SIDE / pxH)
      scale *= shrink
      pxW = safeW * scale
      pxH = safeH * scale
    }

    val bmpW = pxW.toInt().coerceAtLeast(64)
    val bmpH = pxH.toInt().coerceAtLeast(36)
    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val isDark = WidgetPalettes.resolveIsDark(context, config.appearanceMode)
    val palette = WidgetPalettes.resolve(context, config.themePreset, isDark)
    val clockSpec = drawWidget(
      canvas = canvas,
      widthDp = safeW,
      heightDp = safeH,
      scaleX = bmpW / safeW,
      scaleY = bmpH / safeH,
      config = config,
      weather = weather,
      palette = palette,
      nowMillis = nowMillis,
      context = context,
      drawClockText = drawClockText,
    )
    return RenderedWidgetResult(bitmap = bitmap, clockSpec = clockSpec)
  }

  fun drawWidget(
    canvas: Canvas,
    widthDp: Float,
    heightDp: Float,
    scaleX: Float,
    scaleY: Float,
    config: WidgetConfig,
    weather: WeatherData?,
    palette: WidgetPalette,
    nowMillis: Long,
    context: Context,
    drawClockText: Boolean = true,
  ): ClockOverlaySpec? {
    if (widthDp <= 10f || heightDp <= 10f) return null
    val tz = weather?.timezone ?: config.customTimeZone
    val parts = TimeFormatUtils.zonedParts(nowMillis, tz)
    val srMin = weather?.sunriseMinutes ?: (6 * 60)
    val ssMin = weather?.sunsetMinutes ?: (18 * 60)
    val isNight = TimeFormatUtils.isNight(parts, srMin, ssMin)
    val conditionText = weather?.condition?.takeIf { it.isNotBlank() } ?: "--"

    val strings = RenderStrings(
      temp = weather?.let { "${config.temperatureUnit.convert(it.tempCelsius)}°" } ?: "--°",
      condition = conditionText,
      high = weather?.let { "${config.temperatureUnit.convert(it.highCelsius)}°" } ?: "--°",
      low = weather?.let { "${config.temperatureUnit.convert(it.lowCelsius)}°" } ?: "--°",
      aqiValue = weather?.aqi?.toString(),
      aqiInt = weather?.aqi,
      city = (weather?.cityName ?: config.customCityName)?.takeIf { it.isNotBlank() },
      iconKind = if (weather != null) WmoWeatherMapper.resolveIconKind(conditionText, isNight)
      else if (isNight) WeatherIconKind.MOON else WeatherIconKind.SUN,
      sunriseLabel = TimeFormatUtils.formatMinutesLabel(srMin, config.use24Hour),
      sunsetLabel = TimeFormatUtils.formatMinutesLabel(ssMin, config.use24Hour),
      sunriseMin = srMin,
      sunsetMin = ssMin,
      parts = parts,
      isNight = isNight,
      dayPct = parts.dayProgressPercent,
    )

    val canShadow = config.textShadow &&
      (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P || !canvas.isHardwareAccelerated)

    val clockTz = if (config.locationMode == LocationMode.CUSTOM) {
      weather?.timezone?.takeIf { it.isNotBlank() && it != "auto" }
        ?: config.customTimeZone?.takeIf { it.isNotBlank() && it != "auto" }
    } else {
      null
    }

    canvas.save()
    canvas.scale(scaleX, scaleY)

    drawPanelBackground(canvas, widthDp, heightDp, config, palette)

    val mode = when {
      widthDp < 128f && heightDp < 84f -> LayoutMode.MICRO
      heightDp <= 58f -> LayoutMode.ULTRA_SHORT
      heightDp <= 155f && widthDp >= 198f -> LayoutMode.COMPACT_BANNER
      widthDp < 198f -> LayoutMode.NARROW_TALL
      else -> LayoutMode.STANDARD_FULL
    }

    val clockSpec = when (mode) {
      LayoutMode.MICRO -> drawMicro(canvas, widthDp, heightDp, config, strings, palette, canShadow, context, drawClockText, clockTz)
      LayoutMode.ULTRA_SHORT -> drawUltraShort(canvas, widthDp, heightDp, config, strings, palette, canShadow, context, drawClockText, clockTz)
      LayoutMode.COMPACT_BANNER -> drawCompactBanner(canvas, widthDp, heightDp, config, strings, palette, canShadow, context, drawClockText, clockTz)
      LayoutMode.NARROW_TALL -> drawNarrowTall(canvas, widthDp, heightDp, config, strings, palette, canShadow, context, drawClockText, clockTz)
      LayoutMode.STANDARD_FULL -> drawStandardFull(canvas, widthDp, heightDp, config, strings, palette, canShadow, context, drawClockText, clockTz)
    }

    canvas.restore()
    return clockSpec
  }

  private fun drawPanelBackground(
    canvas: Canvas,
    w: Float,
    h: Float,
    config: WidgetConfig,
    palette: WidgetPalette,
  ) {
    val cqmin = min(w, h)
    val radius = min(config.cornerRadiusDp, cqmin * 0.48f)
    val inset = 0.5f
    val rect = RectF(inset, inset, w - inset, h - inset)
    val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

    val opacity = config.effectiveOpacity(palette.isDark)
    val borderAlpha = config.borderOpacity.coerceIn(0f, 1f)

    canvas.save()
    canvas.clipPath(clipPath)

    if (opacity > 0.005f) {
      val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.surfaceContainerLow.withAlphaFraction(opacity)
      }
      canvas.drawRect(rect, basePaint)
    }

    if (config.ambientGlow && (opacity > 0.02f || borderAlpha > 0.05f)) {
      val glowScale = max(0.35f, opacity) * borderAlpha
      val primaryAlpha = (if (palette.isDark) 0.22f else 0.11f) * glowScale
      val tertiaryAlpha = (if (palette.isDark) 0.16f else 0.08f) * glowScale

      val g1Radius = max(w, h) * 0.72f
      val g1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          w * 0.12f,
          0f,
          g1Radius.coerceAtLeast(1f),
          intArrayOf(palette.primary.withAlphaFraction(primaryAlpha), Color.TRANSPARENT),
          floatArrayOf(0f, 1f),
          Shader.TileMode.CLAMP,
        )
      }
      canvas.drawRect(rect, g1)

      val g2Radius = max(w, h) * 0.65f
      val g2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          w * 0.92f,
          h,
          g2Radius.coerceAtLeast(1f),
          intArrayOf(palette.tertiary.withAlphaFraction(tertiaryAlpha), Color.TRANSPARENT),
          floatArrayOf(0f, 1f),
          Shader.TileMode.CLAMP,
        )
      }
      canvas.drawRect(rect, g2)
    }

    // Subtle top specular highlight matching `inset 0 1px 0 var(--edge-top)`
    if (borderAlpha > 0.01f) {
      val topHighlightAlpha = (if (palette.isDark) 0.26f else 0.80f) * borderAlpha
      val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
        shader = LinearGradient(
          0f,
          inset,
          0f,
          inset + max(10f, radius * 0.65f),
          intArrayOf(Color.WHITE.withAlphaFraction(topHighlightAlpha), Color.TRANSPARENT),
          floatArrayOf(0f, 1f),
          Shader.TileMode.CLAMP,
        )
      }
      canvas.drawRoundRect(
        RectF(inset + 0.6f, inset + 0.6f, w - inset - 0.6f, h - inset - 0.6f),
        radius,
        radius,
        topPaint,
      )
    }

    canvas.restore()

    // Crisp outer glass edge
    if (borderAlpha > 0.01f) {
      val edgeAlpha = (if (palette.isDark) 0.16f else 0.12f) * borderAlpha
      val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.0f
        color = palette.onSurface.withAlphaFraction(edgeAlpha)
      }
      canvas.drawRoundRect(rect, radius, radius, strokePaint)
    }
  }

  private fun drawMicro(
    canvas: Canvas,
    w: Float,
    h: Float,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
    drawClockText: Boolean,
    clockTimeZoneId: String?,
  ): ClockOverlaySpec? {
    val pad = clamp(min(w, h) * 0.11f, 6f, 12f)
    val availW = w - pad * 2f
    val availH = h - pad * 2f
    val showClock = config.showClock && availH >= 42f

    if (showClock) {
      val topCy = pad + availH * 0.30f
      val tempSize = clamp(min(availW * 0.24f, availH * 0.34f), 13f, 22f)
      drawTempCluster(
        canvas = canvas,
        rightX = w / 2f,
        centerY = topCy,
        temp = s.temp,
        iconKind = if (config.showWeatherIcon) s.iconKind else null,
        tempSize = tempSize,
        alignCenter = true,
        config = config,
        palette = palette,
        canShadow = canShadow,
        context = context,
      )
      val clockCy = pad + availH * 0.72f
      return drawClockStack(
        canvas = canvas,
        canvasW = w,
        canvasH = h,
        centerX = w / 2f,
        centerY = clockCy,
        maxWidth = availW,
        maxHeight = availH * 0.48f,
        baseSize = clamp(availH * 0.36f, 12f, 24f),
        showWeekday = false,
        showPeriod = false,
        config = config,
        s = s,
        palette = palette,
        canShadow = canShadow,
        context = context,
        drawClockText = drawClockText,
        clockTimeZoneId = clockTimeZoneId,
      )
    } else {
      val tempSize = clamp(min(availW * 0.30f, availH * 0.56f), 14f, 28f)
      drawTempCluster(
        canvas = canvas,
        rightX = w / 2f,
        centerY = h / 2f,
        temp = s.temp,
        iconKind = if (config.showWeatherIcon) s.iconKind else null,
        tempSize = tempSize,
        alignCenter = true,
        config = config,
        palette = palette,
        canShadow = canShadow,
        context = context,
      )
      return null
    }
  }

  private fun drawUltraShort(
    canvas: Canvas,
    w: Float,
    h: Float,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
    drawClockText: Boolean,
    clockTimeZoneId: String?,
  ): ClockOverlaySpec? {
    val padX = clamp(w * 0.045f, 10f, 18f)
    val cy = h / 2f
    val innerW = w - padX * 2f
    val tempSize = clamp(min(h * 0.50f, w * 0.10f), 16f, 26f)

    if (config.showClock && w >= 190f) {
      val rightW = drawTempCluster(
        canvas = canvas,
        rightX = w - padX,
        centerY = cy,
        temp = s.temp,
        iconKind = if (config.showWeatherIcon) s.iconKind else null,
        tempSize = tempSize,
        alignCenter = false,
        config = config,
        palette = palette,
        canShadow = canShadow,
        context = context,
      )

      var leftW = 0f
      if (config.showCondition && w >= 240f) {
        val condPaint = bodyPaint(context, config, clamp(h * 0.25f, 10.5f, 13f), 700, palette.tertiary)
        val maxCondW = (innerW - rightW) * 0.36f
        val text = ellipsize(s.condition, condPaint, maxCondW)
        drawCenteredText(canvas, text, padX, cy, condPaint)
        leftW = condPaint.measureText(text)
      }

      val centerAvailW = (innerW - max(leftW, rightW) * 2f - 12f).coerceAtLeast(innerW * 0.32f)
      return drawClockStack(
        canvas = canvas,
        canvasW = w,
        canvasH = h,
        centerX = w / 2f,
        centerY = cy,
        maxWidth = centerAvailW,
        maxHeight = h * 0.72f,
        baseSize = clamp(h * 0.48f, 15f, 26f),
        showWeekday = false,
        showPeriod = w >= 260f,
        config = config,
        s = s,
        palette = palette,
        canShadow = canShadow,
        context = context,
        drawClockText = drawClockText,
        clockTimeZoneId = clockTimeZoneId,
      )
    } else if (config.showClock) {
      val spec = drawClockStack(
        canvas = canvas,
        canvasW = w,
        canvasH = h,
        centerX = padX + innerW * 0.30f,
        centerY = cy,
        maxWidth = innerW * 0.54f,
        maxHeight = h * 0.70f,
        baseSize = clamp(h * 0.44f, 14f, 22f),
        showWeekday = false,
        showPeriod = false,
        config = config,
        s = s,
        palette = palette,
        canShadow = canShadow,
        context = context,
        drawClockText = drawClockText,
        clockTimeZoneId = clockTimeZoneId,
      )
      drawTempCluster(
        canvas = canvas,
        rightX = w - padX,
        centerY = cy,
        temp = s.temp,
        iconKind = if (config.showWeatherIcon) s.iconKind else null,
        tempSize = clamp(tempSize * 0.9f, 14f, 22f),
        alignCenter = false,
        config = config,
        palette = palette,
        canShadow = canShadow,
        context = context,
      )
      return spec
    } else {
      drawTempCluster(
        canvas = canvas,
        rightX = w - padX,
        centerY = cy,
        temp = s.temp,
        iconKind = if (config.showWeatherIcon) s.iconKind else null,
        tempSize = tempSize,
        alignCenter = false,
        config = config,
        palette = palette,
        canShadow = canShadow,
        context = context,
      )
      if (config.showCondition) {
        val condPaint = bodyPaint(context, config, clamp(h * 0.27f, 11f, 14f), 700, palette.tertiary)
        drawCenteredText(canvas, ellipsize(s.condition, condPaint, innerW * 0.55f), padX, cy, condPaint)
      }
      return null
    }
  }

  private fun drawCompactBanner(
    canvas: Canvas,
    w: Float,
    h: Float,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
    drawClockText: Boolean,
    clockTimeZoneId: String?,
  ): ClockOverlaySpec? {
    val padY = clamp(h * 0.085f, 8f, 15f)
    val padX = clamp(w * 0.048f, 12f, 22f)
    val innerW = w - padX * 2f

    val showSolar = config.showSolarTrack && h >= 64f
    val showSunLabels = showSolar && (config.showSunTimes || config.showDayProgress) && h >= 86f
    val solarHeight = when {
      !showSolar -> 0f
      showSunLabels -> clamp(h * 0.30f, 30f, 44f)
      else -> clamp(h * 0.16f, 13f, 19f)
    }

    val topAreaTop = padY
    val topAreaBottom = h - padY - solarHeight
    val topAreaH = (topAreaBottom - topAreaTop).coerceAtLeast(24f)
    val topCy = topAreaTop + topAreaH * 0.5f

    val tempSize = clamp(min(w * 0.095f, topAreaH * 0.52f), 19f, 36f)
    val rightW = drawTempCluster(
      canvas = canvas,
      rightX = w - padX,
      centerY = topCy,
      temp = s.temp,
      iconKind = if (config.showWeatherIcon) s.iconKind else null,
      tempSize = tempSize,
      alignCenter = false,
      config = config,
      palette = palette,
      canShadow = canShadow,
      context = context,
    )

    val maxLeftW = if (config.showClock) innerW * 0.32f else (innerW - rightW - 12f).coerceAtLeast(48f)
    val leftW = drawSummaryBlock(
      canvas = canvas,
      leftX = padX,
      centerY = topCy,
      maxWidth = maxLeftW,
      maxHeight = topAreaH,
      widgetWidth = w,
      widgetHeight = h,
      allowAqi = w >= 285f,
      config = config,
      s = s,
      palette = palette,
      canShadow = canShadow,
      context = context,
    )

    var clockSpec: ClockOverlaySpec? = null
    if (config.showClock) {
      val safeLeft = padX + leftW + 8f
      val safeRight = w - padX - rightW - 8f
      val gapW = (safeRight - safeLeft).coerceAtLeast(40f)
      val symmetricHalf = min(w / 2f - safeLeft, safeRight - w / 2f)
      val clockCenterX = if (symmetricHalf >= 34f) w / 2f else (safeLeft + safeRight) / 2f
      val clockMaxW = if (symmetricHalf >= 34f) symmetricHalf * 2f else gapW
      val showWd = (config.showWeekday || config.showDate) && topAreaH >= 44f
      val baseClock = clamp(min(w * 0.088f, topAreaH * (if (showWd) 0.50f else 0.66f)), 16f, 38f)

      clockSpec = drawClockStack(
        canvas = canvas,
        canvasW = w,
        canvasH = h,
        centerX = clockCenterX,
        centerY = topCy,
        maxWidth = clockMaxW,
        maxHeight = topAreaH * 0.96f,
        baseSize = baseClock,
        showWeekday = showWd,
        showPeriod = clockMaxW >= 78f,
        config = config,
        s = s,
        palette = palette,
        canShadow = canShadow,
        context = context,
        drawClockText = drawClockText,
        clockTimeZoneId = clockTimeZoneId,
      )
    }

    if (showSolar) {
      drawSolarTimeline(
        canvas = canvas,
        leftX = padX,
        topY = topAreaBottom + 2f,
        width = innerW,
        height = solarHeight - 2f,
        showLabels = showSunLabels,
        compact = true,
        config = config,
        s = s,
        palette = palette,
        context = context,
      )
    }
    return clockSpec
  }

  private fun drawNarrowTall(
    canvas: Canvas,
    w: Float,
    h: Float,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
    drawClockText: Boolean,
    clockTimeZoneId: String?,
  ): ClockOverlaySpec? {
    val cqmin = min(w, h)
    val padX = clamp(w * 0.085f, 9f, 16f)
    val padY = clamp(h * 0.065f, 9f, 18f)
    val innerW = w - padX * 2f
    val innerH = h - padY * 2f

    val showSolar = config.showSolarTrack && h >= 115f
    val showSolarPill = showSolar && config.showDayProgress && h >= 145f && w >= 120f
    val showSolarTimes = showSolar && config.showSunTimes && h >= 175f && w >= 150f
    val solarH = when {
      !showSolar -> 0f
      showSolarTimes -> clamp(h * 0.19f, 30f, 40f)
      showSolarPill -> clamp(h * 0.18f, 26f, 34f)
      else -> clamp(h * 0.11f, 12f, 17f)
    }

    val tempSize = clamp(min(innerW * 0.28f, innerH * 0.22f), 17f, 32f)
    val showCond = config.showCondition && h >= 100f
    val showRange = config.showHighLow && h >= 135f && w >= 115f
    val condH = if (showCond) clamp(cqmin * 0.095f, 10.5f, 13.5f) + 4f else 0f
    val rangeH = if (showRange) 18f else 0f

    val topStart = padY
    drawTempCluster(
      canvas = canvas,
      rightX = w / 2f,
      centerY = topStart + tempSize * 0.48f,
      temp = s.temp,
      iconKind = if (config.showWeatherIcon) s.iconKind else null,
      tempSize = tempSize,
      alignCenter = true,
      config = config,
      palette = palette,
      canShadow = canShadow,
      context = context,
    )

    var cursorY = topStart + tempSize + 2f
    if (showCond) {
      val condPaint = bodyPaint(context, config, clamp(cqmin * 0.092f, 10.5f, 13f), 700, palette.tertiary)
      val label = if (config.showCity && !s.city.isNullOrBlank()) "${s.city} · ${s.condition}" else s.condition
      val text = ellipsize(label, condPaint, innerW)
      drawCenteredText(canvas, text, w / 2f - condPaint.measureText(text) / 2f, cursorY + condH * 0.42f, condPaint)
      cursorY += condH
    }
    if (showRange) {
      val pillTextSize = clamp(cqmin * 0.072f, 9f, 11f)
      drawRangePillCentered(canvas, w / 2f, cursorY + rangeH * 0.5f, pillTextSize, s, config, palette, context)
      cursorY += rangeH
    }

    var clockSpec: ClockOverlaySpec? = null
    if (config.showClock) {
      val midTop = cursorY + 4f
      val midBottom = h - padY - solarH - (if (showSolar) 4f else 0f)
      val midH = (midBottom - midTop).coerceAtLeast(20f)
      val showWd = (config.showWeekday || config.showDate) && midH >= 38f
      clockSpec = drawClockStack(
        canvas = canvas,
        canvasW = w,
        canvasH = h,
        centerX = w / 2f,
        centerY = midTop + midH * 0.5f,
        maxWidth = innerW,
        maxHeight = midH,
        baseSize = clamp(min(innerW * 0.34f, midH * 0.62f), 16f, 44f),
        showWeekday = showWd,
        showPeriod = w >= 122f,
        config = config,
        s = s,
        palette = palette,
        canShadow = canShadow,
        context = context,
        drawClockText = drawClockText,
        clockTimeZoneId = clockTimeZoneId,
      )
    }

    if (showSolar) {
      drawSolarTimeline(
        canvas = canvas,
        leftX = padX,
        topY = h - padY - solarH,
        width = innerW,
        height = solarH,
        showLabels = showSolarPill || showSolarTimes,
        compact = true,
        hideEndpoints = !showSolarTimes,
        config = config,
        s = s,
        palette = palette,
        context = context,
      )
    }
    return clockSpec
  }

  private fun drawStandardFull(
    canvas: Canvas,
    w: Float,
    h: Float,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
    drawClockText: Boolean,
    clockTimeZoneId: String?,
  ): ClockOverlaySpec? {
    val cqmin = min(w, h)
    val padY = clamp(cqmin * 0.055f, 12f, 24f)
    val padX = clamp(cqmin * 0.070f, 16f, 26f)
    val innerW = w - padX * 2f

    // Top weather header
    val tempSize = clamp(min(w * 0.12f, h * 0.24f), 22f, 46f)
    val topH = max(tempSize * 1.05f, 42f)
    val topCy = padY + topH * 0.5f

    val rightW = drawTempCluster(
      canvas = canvas,
      rightX = w - padX,
      centerY = topCy,
      temp = s.temp,
      iconKind = if (config.showWeatherIcon) s.iconKind else null,
      tempSize = tempSize,
      alignCenter = false,
      config = config,
      palette = palette,
      canShadow = canShadow,
      context = context,
    )

    val maxLeftW = (innerW - rightW - 10f).coerceAtLeast(60f)
    drawSummaryBlock(
      canvas = canvas,
      leftX = padX,
      centerY = topCy,
      maxWidth = maxLeftW,
      maxHeight = topH + 6f,
      widgetWidth = w,
      widgetHeight = h,
      allowAqi = w >= 218f,
      config = config,
      s = s,
      palette = palette,
      canShadow = canShadow,
      context = context,
    )

    // Bottom solar timeline
    val showSolar = config.showSolarTrack
    val showLabels = showSolar && (config.showSunTimes || config.showDayProgress)
    val solarH = when {
      !showSolar -> 0f
      showLabels -> clamp(cqmin * 0.22f, 42f, 58f)
      else -> clamp(cqmin * 0.11f, 20f, 28f)
    }

    if (showSolar) {
      drawSolarTimeline(
        canvas = canvas,
        leftX = padX,
        topY = h - padY - solarH,
        width = innerW,
        height = solarH,
        showLabels = showLabels,
        compact = false,
        config = config,
        s = s,
        palette = palette,
        context = context,
      )
    }

    // Center clock
    if (config.showClock) {
      val midTop = padY + topH + clamp(cqmin * 0.025f, 4f, 12f)
      val midBottom = h - padY - solarH - (if (showSolar) clamp(cqmin * 0.025f, 4f, 12f) else 0f)
      val midH = (midBottom - midTop).coerceAtLeast(24f)
      val showWd = config.showWeekday || config.showDate
      val baseClock = clamp(min(w * 0.175f, midH * (if (showWd) 0.72f else 0.86f)), 24f, 76f)

      return drawClockStack(
        canvas = canvas,
        canvasW = w,
        canvasH = h,
        centerX = w / 2f,
        centerY = midTop + midH * 0.5f,
        maxWidth = innerW,
        maxHeight = midH,
        baseSize = baseClock,
        showWeekday = showWd,
        showPeriod = true,
        config = config,
        s = s,
        palette = palette,
        canShadow = canShadow,
        context = context,
        drawClockText = drawClockText,
        clockTimeZoneId = clockTimeZoneId,
      )
    }
    return null
  }

  private fun drawTempCluster(
    canvas: Canvas,
    rightX: Float,
    centerY: Float,
    temp: String,
    iconKind: WeatherIconKind?,
    tempSize: Float,
    alignCenter: Boolean,
    config: WidgetConfig,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
  ): Float {
    val paint = bodyPaint(context, config, tempSize, 800, palette.primary).apply {
      letterSpacing = -0.04f
      if (canShadow && palette.isDark) {
        setShadowLayer(tempSize * 0.28f, 0f, 1.5f, palette.primary.withAlphaFraction(0.32f))
      }
    }
    val textW = paint.measureText(temp)
    val iconSize = if (iconKind != null) tempSize * 0.78f else 0f
    val gap = if (iconKind != null) clamp(tempSize * 0.22f, 4f, 10f) else 0f
    val totalW = iconSize + gap + textW

    val startX = if (alignCenter) rightX - totalW / 2f else rightX - totalW
    if (iconKind != null) {
      WidgetVectorIcons.drawWeatherIcon(
        canvas = canvas,
        kind = iconKind,
        cx = startX + iconSize / 2f,
        cy = centerY,
        size = iconSize,
        color = palette.primary,
      )
    }
    drawCenteredText(canvas, temp, startX + iconSize + gap, centerY, paint)
    return totalW
  }

  private fun drawSummaryBlock(
    canvas: Canvas,
    leftX: Float,
    centerY: Float,
    maxWidth: Float,
    maxHeight: Float,
    widgetWidth: Float,
    widgetHeight: Float,
    allowAqi: Boolean,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
  ): Float {
    val cqmin = min(widgetWidth, widgetHeight)
    val condSize = clamp(min(widgetWidth * 0.043f, widgetHeight * 0.135f), 11.5f, 16.5f)
    val aqiSize = clamp(min(widgetWidth * 0.028f, widgetHeight * 0.088f), 8.5f, 11f)
    val rangeSize = clamp(min(widgetWidth * 0.032f, widgetHeight * 0.105f), 9.5f, 12.5f)
    val rowGap = clamp(cqmin * 0.016f, 4f, 7f)

    val showAqi = allowAqi && config.showAqi && s.aqiValue != null
    val showTopRow = config.showCondition || showAqi
    val showRange = config.showHighLow
    val showCity = config.showCity && !s.city.isNullOrBlank() && maxHeight >= 38f

    val condPaint = bodyPaint(context, config, condSize, 800, palette.tertiary).apply {
      letterSpacing = -0.02f
      if (canShadow && palette.isDark) {
        setShadowLayer(4f, 0f, 1f, Color.BLACK.withAlphaFraction(0.32f))
      }
    }
    val topRowH = if (showTopRow) max(condSize * 1.15f, if (showAqi) aqiSize + 7f else 0f) else 0f
    val rangeH = if (showRange) rangeSize + 7f else 0f
    val citySize = clamp(rangeSize * 0.88f, 8.5f, 11f)
    val cityInline = showCity && showRange && maxWidth >= 145f
    val cityRowH = if (showCity && !cityInline) citySize + 4f else 0f

    var totalH = topRowH + rangeH + cityRowH
    val rowCount = listOf(showTopRow, showRange, showCity && !cityInline).count { it }
    if (rowCount > 1) totalH += rowGap * (rowCount - 1)

    var cursorY = centerY - totalH / 2f
    var usedMaxW = 0f

    if (showTopRow) {
      val rowCy = cursorY + topRowH / 2f
      var x = leftX

      val aqiLabel = if (showAqi) "AQI ${s.aqiValue}" else null
      val aqiPaint = bodyPaint(context, config, aqiSize, 800, palette.onTertiaryContainer).apply {
        letterSpacing = 0.05f
      }
      val aqiPadX = clamp(widgetWidth * 0.020f, 6f, 9.5f)
      val aqiPillW = if (aqiLabel != null) aqiPaint.measureText(aqiLabel) + aqiPadX * 2f else 0f
      val aqiGap = if (config.showCondition && aqiLabel != null) 5.5f else 0f

      val canFitAqi = aqiLabel != null && (!config.showCondition || maxWidth - aqiPillW - aqiGap >= 38f)

      if (config.showCondition) {
        val availCondW = if (canFitAqi) maxWidth - aqiPillW - aqiGap else maxWidth
        val text = ellipsize(s.condition, condPaint, availCondW.coerceAtLeast(18f))
        drawCenteredText(canvas, text, x, rowCy, condPaint)
        x += condPaint.measureText(text)
      }

      if (canFitAqi && aqiLabel != null) {
        if (config.showCondition) x += aqiGap
        val (aqiBg, aqiInk) = resolveAqiColors(s.aqiInt ?: 50, palette)
        val pillH = aqiSize + 6.5f
        drawPill(
          canvas = canvas,
          rect = RectF(x, rowCy - pillH / 2f, x + aqiPillW, rowCy + pillH / 2f),
          fillColor = aqiBg,
          strokeColor = aqiInk.withAlphaFraction(0.30f),
        )
        aqiPaint.color = aqiInk
        drawCenteredText(canvas, aqiLabel, x + aqiPadX, rowCy, aqiPaint)
        x += aqiPillW
      }

      usedMaxW = max(usedMaxW, x - leftX)
      cursorY += topRowH + rowGap
    }

    if (showRange) {
      val rowCy = cursorY + rangeH / 2f
      val pillW = drawRangePill(canvas, leftX, rowCy, rangeSize, s, config, palette, context)
      var rowEndX = leftX + pillW
      if (cityInline && !s.city.isNullOrBlank()) {
        val cityPaint = bodyPaint(context, config, citySize, 700, palette.onSurfaceVariant)
        val availCityW = (leftX + maxWidth) - (rowEndX + 6f)
        if (availCityW >= 28f) {
          val cityText = ellipsize(s.city, cityPaint, availCityW)
          drawCenteredText(canvas, cityText, rowEndX + 6f, rowCy, cityPaint)
          rowEndX += 6f + cityPaint.measureText(cityText)
        }
      }
      usedMaxW = max(usedMaxW, rowEndX - leftX)
      cursorY += rangeH + rowGap
    }

    if (showCity && !cityInline && !s.city.isNullOrBlank()) {
      val cityPaint = bodyPaint(context, config, citySize, 700, palette.onSurfaceVariant)
      val text = ellipsize(s.city, cityPaint, maxWidth)
      drawCenteredText(canvas, text, leftX, cursorY + cityRowH / 2f, cityPaint)
      usedMaxW = max(usedMaxW, cityPaint.measureText(text))
    }

    return usedMaxW
  }

  private fun drawRangePill(
    canvas: Canvas,
    leftX: Float,
    centerY: Float,
    textSize: Float,
    s: RenderStrings,
    config: WidgetConfig,
    palette: WidgetPalette,
    context: Context,
  ): Float {
    val hiText = "↑ ${s.high}"
    val dotText = " · "
    val loText = "↓ ${s.low}"
    val hiPaint = bodyPaint(context, config, textSize, 800, palette.primary)
    val dotPaint = bodyPaint(context, config, textSize, 700, palette.onSecondaryContainer.withAlphaFactor(0.55f))
    val loPaint = bodyPaint(context, config, textSize, 700, palette.onSecondaryContainer)

    val padX = clamp(textSize * 0.68f, 6.5f, 10f)
    val pillW = padX * 2f + hiPaint.measureText(hiText) + dotPaint.measureText(dotText) + loPaint.measureText(loText)
    val pillH = textSize + 6.5f

    drawPill(
      canvas = canvas,
      rect = RectF(leftX, centerY - pillH / 2f, leftX + pillW, centerY + pillH / 2f),
      fillColor = palette.secondaryContainer.withAlphaFraction(0.68f),
      strokeColor = palette.outlineVariant.withAlphaFactor(0.75f),
    )

    var x = leftX + padX
    drawCenteredText(canvas, hiText, x, centerY, hiPaint)
    x += hiPaint.measureText(hiText)
    drawCenteredText(canvas, dotText, x, centerY, dotPaint)
    x += dotPaint.measureText(dotText)
    drawCenteredText(canvas, loText, x, centerY, loPaint)
    return pillW
  }

  private fun drawRangePillCentered(
    canvas: Canvas,
    centerX: Float,
    centerY: Float,
    textSize: Float,
    s: RenderStrings,
    config: WidgetConfig,
    palette: WidgetPalette,
    context: Context,
  ) {
    val hiPaint = bodyPaint(context, config, textSize, 800, palette.primary)
    val dotPaint = bodyPaint(context, config, textSize, 700, palette.onSecondaryContainer.withAlphaFactor(0.55f))
    val loPaint = bodyPaint(context, config, textSize, 700, palette.onSecondaryContainer)
    val padX = clamp(textSize * 0.68f, 6f, 9f)
    val totalW = padX * 2f +
      hiPaint.measureText("↑ ${s.high}") +
      dotPaint.measureText(" · ") +
      loPaint.measureText("↓ ${s.low}")
    drawRangePill(canvas, centerX - totalW / 2f, centerY, textSize, s, config, palette, context)
  }

  private fun drawClockStack(
    canvas: Canvas,
    canvasW: Float,
    canvasH: Float,
    centerX: Float,
    centerY: Float,
    maxWidth: Float,
    maxHeight: Float,
    baseSize: Float,
    showWeekday: Boolean,
    showPeriod: Boolean,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    canShadow: Boolean,
    context: Context,
    drawClockText: Boolean,
    clockTimeZoneId: String?,
  ): ClockOverlaySpec {
    // When emitting a native TextClock spec, size against the widest time sample so ticking never clips or wraps.
    val hrStr = if (drawClockText) s.parts.hourDisplay(config.use24Hour) else if (config.use24Hour) "23" else "12"
    val minStr = if (drawClockText) s.parts.minuteDisplay else "58"
    val periodStr = if (showPeriod && !config.use24Hour) {
      if (drawClockText) s.parts.period else "PM"
    } else null

    val hasWd = showWeekday && config.showWeekday
    val hasDate = showWeekday && config.showDate
    val wdLabel = if (hasWd || hasDate) {
      buildString {
        if (hasWd) append(if (drawClockText) s.parts.weekdayUpper else "WEDNESDAY")
        if (hasDate) {
          if (isNotEmpty()) append(" · ")
          append(if (drawClockText) s.parts.shortDateUpper else "SEP 28")
        }
      }.takeIf { it.isNotBlank() }
    } else null

    val wdSize = clamp(baseSize * 0.25f, 8.5f, 14.5f)
    val wdGap = if (wdLabel != null) clamp(baseSize * 0.14f, 4f, 9f) else 0f
    val wdReserve = if (wdLabel != null) wdSize + wdGap else 0f

    val desiredClockSize = baseSize * config.clockFont.clockScaleBoost * config.clockScale
    val maxClockH = (maxHeight - wdReserve).coerceAtLeast(14f)
    var clockSize = min(desiredClockSize, maxClockH / 0.88f)

    val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    WidgetTypefaceCache.apply(clockPaint, context, config.clockFont, config.clockFont.defaultWeight)
    clockPaint.letterSpacing = config.clockFont.clockTrackingEm
    clockPaint.fontFeatureSettings = "tnum"

    val periodPaint = bodyPaint(context, config, 10f, 800, palette.primary).apply {
      letterSpacing = 0.08f
    }

    fun measureClockWidth(size: Float): Float {
      clockPaint.textSize = size
      val hrW = clockPaint.measureText(hrStr)
      val colonW = clockPaint.measureText(":")
      val minW = clockPaint.measureText(minStr)
      val colonMargin = size * 0.075f
      var wSum = hrW + colonMargin + colonW + colonMargin + minW
      if (periodStr != null) {
        periodPaint.textSize = (size * 0.30f / config.clockFont.clockScaleBoost).coerceAtLeast(8f)
        wSum += size * 0.085f + periodPaint.measureText(periodStr)
      }
      return wSum
    }

    val measured = measureClockWidth(clockSize)
    if (measured > maxWidth && measured > 1f) {
      clockSize *= (maxWidth / measured)
    }
    if (!drawClockText) {
      clockSize *= 0.93f
    }
    clockSize = clockSize.coerceAtLeast(11f)
    clockPaint.textSize = clockSize

    val hourColor = palette.onSurface
    val colonColor = if (config.twoToneClock) {
      blendArgb(palette.onSurface, palette.primary, 0.45f)
    } else {
      palette.onSurface.withAlphaFactor(0.85f)
    }
    val minuteColor = if (config.twoToneClock) {
      blendArgb(palette.primary, palette.onSurface, 0.16f)
    } else {
      palette.onSurface
    }
    val periodColor = palette.primary
    val metaColor = palette.primary.withAlphaFactor(0.96f)
    val periodSize = (clockSize * 0.30f / config.clockFont.clockScaleBoost).coerceAtLeast(8f)
    val colonMargin = clockSize * 0.075f
    val periodGap = if (periodStr != null) clockSize * 0.085f else 0f

    var fittedMetaSize = wdSize
    if (!drawClockText && wdLabel != null) {
      val probePaint = bodyPaint(context, config, wdSize, 800, metaColor).apply {
        letterSpacing = 0.16f
      }
      val mw = probePaint.measureText(wdLabel)
      if (mw > maxWidth && maxWidth > 8f) {
        fittedMetaSize = (wdSize * (maxWidth / mw) * 0.94f).coerceAtLeast(7.5f)
      }
    }

    val halfW = min(maxWidth / 2f, min(centerX, canvasW - centerX)).coerceAtLeast(16f)
    val halfH = min(maxHeight / 2f, min(centerY, canvasH - centerY)).coerceAtLeast(12f)
    val slotLeft = (centerX - halfW).coerceIn(0f, canvasW)
    val slotRight = (centerX + halfW).coerceIn(slotLeft, canvasW)
    val slotTop = (centerY - halfH).coerceIn(0f, canvasH)
    val slotBottom = (centerY + halfH).coerceIn(slotTop, canvasH)

    val overlaySpec = ClockOverlaySpec(
      visible = true,
      slotPadLeftDp = slotLeft,
      slotPadTopDp = slotTop,
      slotPadRightDp = (canvasW - slotRight).coerceAtLeast(0f),
      slotPadBottomDp = (canvasH - slotBottom).coerceAtLeast(0f),
      clockSizeDp = clockSize,
      periodSizeDp = periodSize,
      metaSizeDp = fittedMetaSize,
      colonMarginDp = colonMargin,
      colonLiftDp = clockSize * 0.06f,
      periodGapDp = periodGap,
      periodLiftDp = clockSize * 0.08f,
      metaGapDp = wdGap,
      showPeriod = showPeriod && !config.use24Hour,
      showWeekday = hasWd,
      showDate = hasDate,
      use24Hour = config.use24Hour,
      hourColor = hourColor,
      colonColor = colonColor,
      minuteColor = minuteColor,
      periodColor = periodColor,
      metaColor = metaColor,
      timeZoneId = clockTimeZoneId,
    )

    if (!drawClockText) {
      return overlaySpec
    }

    val bounds = Rect()
    clockPaint.getTextBounds("0", 0, 1, bounds)
    val digitVisualH = bounds.height().toFloat().coerceAtLeast(clockSize * 0.68f)

    val totalStackH = digitVisualH + wdReserve
    val clockVisualCy = centerY - totalStackH / 2f + digitVisualH / 2f
    val baselineY = clockVisualCy - (bounds.top + bounds.bottom) / 2f

    if (canShadow && palette.isDark) {
      clockPaint.setShadowLayer(clockSize * 0.22f, 0f, 2f, Color.BLACK.withAlphaFraction(0.38f))
    }

    val hrW = clockPaint.measureText(hrStr)
    val colonW = clockPaint.measureText(":")
    val minW = clockPaint.measureText(minStr)
    if (periodStr != null) {
      periodPaint.textSize = periodSize
    }
    val periodW = if (periodStr != null) periodPaint.measureText(periodStr) else 0f
    val finalW = hrW + colonMargin + colonW + colonMargin + minW + periodGap + periodW

    var x = centerX - finalW / 2f

    // Hour
    clockPaint.color = hourColor
    canvas.drawText(hrStr, x, baselineY, clockPaint)
    x += hrW + colonMargin

    // Colon (slightly lifted for optical balance)
    clockPaint.color = colonColor
    canvas.drawText(":", x, baselineY - clockSize * 0.05f, clockPaint)
    x += colonW + colonMargin

    // Minute
    clockPaint.color = minuteColor
    canvas.drawText(minStr, x, baselineY, clockPaint)
    x += minW

    // AM / PM
    if (periodStr != null) {
      x += periodGap
      canvas.drawText(periodStr, x, baselineY - clockSize * 0.04f, periodPaint)
    }

    // Weekday / Date
    if (wdLabel != null) {
      val wdPaint = bodyPaint(context, config, wdSize, 800, metaColor).apply {
        letterSpacing = 0.20f
        if (canShadow && palette.isDark) {
          setShadowLayer(4f, 0f, 1f, Color.BLACK.withAlphaFraction(0.38f))
        }
      }
      val fittedWd = ellipsize(wdLabel, wdPaint, maxWidth)
      val wdW = wdPaint.measureText(fittedWd)
      val wdCy = centerY + totalStackH / 2f - wdSize / 2f
      drawCenteredText(canvas, fittedWd, centerX - wdW / 2f, wdCy, wdPaint)
    }
    return overlaySpec
  }

  private fun drawSolarTimeline(
    canvas: Canvas,
    leftX: Float,
    topY: Float,
    width: Float,
    height: Float,
    showLabels: Boolean,
    compact: Boolean,
    config: WidgetConfig,
    s: RenderStrings,
    palette: WidgetPalette,
    context: Context,
    hideEndpoints: Boolean = false,
  ) {
    // Top hairline divider
    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = palette.onSurface.withAlphaFraction(0.11f * config.borderOpacity.coerceIn(0f, 1f))
      strokeWidth = 1f
    }
    canvas.drawLine(leftX, topY, leftX + width, topY, dividerPaint)

    val topPad = if (compact) 4f else clamp(height * 0.18f, 6f, 12f)
    val trackWrapH = if (compact) clamp(height * 0.38f, 12f, 17f) else clamp(height * 0.36f, 14f, 20f)
    val trackCy = topY + height - trackWrapH / 2f

    if (showLabels) {
      val labelCy = topY + topPad + (trackCy - trackWrapH / 2f - (topY + topPad)) * 0.48f
      val metaSize = if (compact) clamp(width * 0.032f, 9f, 11.5f) else clamp(width * 0.035f, 10.5f, 13.5f)
      val iconSize = clamp(metaSize * 1.12f, 10.5f, 15.5f)
      val pillSize = if (compact) clamp(width * 0.026f, 7.8f, 9.8f) else clamp(width * 0.029f, 9f, 11.5f)

      if (config.showSunTimes && !hideEndpoints && width >= 175f) {
        val metaPaint = bodyPaint(context, config, metaSize, 800, palette.onSurface).apply {
          fontFeatureSettings = "tnum"
        }
        // Sunrise (left)
        WidgetVectorIcons.drawSunHorizonIcon(
          canvas, isSunrise = true, cx = leftX + iconSize / 2f, cy = labelCy, size = iconSize, color = palette.primary
        )
        drawCenteredText(canvas, s.sunriseLabel, leftX + iconSize + 4.5f, labelCy, metaPaint)

        // Sunset (right)
        val ssW = metaPaint.measureText(s.sunsetLabel)
        val ssIconCx = leftX + width - iconSize / 2f
        WidgetVectorIcons.drawSunHorizonIcon(
          canvas, isSunrise = false, cx = ssIconCx, cy = labelCy, size = iconSize, color = palette.primary
        )
        drawCenteredText(canvas, s.sunsetLabel, ssIconCx - iconSize / 2f - 4.5f - ssW, labelCy, metaPaint)
      }

      if (config.showDayProgress && (width >= 215f || hideEndpoints || !config.showSunTimes)) {
        val pctText = String.format(Locale.US, "%.1f%%", s.dayPct)
        val dayText = if (width >= 235f || hideEndpoints) " DAY" else ""
        val pctPaint = bodyPaint(context, config, pillSize, 800, palette.primary).apply {
          letterSpacing = 0.08f
          fontFeatureSettings = "tnum"
        }
        val dayPaint = bodyPaint(context, config, pillSize, 800, palette.onPrimaryContainer).apply {
          letterSpacing = 0.11f
        }
        val padX = if (compact) 6.5f else 9.5f
        val pillW = padX * 2f + pctPaint.measureText(pctText) + dayPaint.measureText(dayText)
        val pillH = pillSize + (if (compact) 5.5f else 7.5f)
        val pillLeft = leftX + (width - pillW) / 2f

        drawPill(
          canvas = canvas,
          rect = RectF(pillLeft, labelCy - pillH / 2f, pillLeft + pillW, labelCy + pillH / 2f),
          fillColor = palette.primaryContainer,
          strokeColor = palette.primary.withAlphaFraction(0.42f),
        )
        var x = pillLeft + padX
        drawCenteredText(canvas, pctText, x, labelCy, pctPaint)
        x += pctPaint.measureText(pctText)
        if (dayText.isNotEmpty()) {
          drawCenteredText(canvas, dayText, x, labelCy, dayPaint)
        }
      }
    }

    // Track
    val trackH = if (compact) 5.0f else clamp(height * 0.13f, 5.2f, 7.2f)
    val trackRect = RectF(leftX, trackCy - trackH / 2f, leftX + width, trackCy + trackH / 2f)
    val trackRadius = trackH / 2f

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = palette.surfaceContainerHighest.withAlphaFraction(0.86f)
    }
    canvas.drawRoundRect(trackRect, trackRadius, trackRadius, trackPaint)

    // Solar daylight gradient segment (exact stops from user's HTML)
    val startFrac = (s.sunriseMin / 1440f).coerceIn(0f, 0.96f)
    val endFrac = (s.sunsetMin / 1440f).coerceIn(startFrac + 0.04f, 1f)
    val dayLeft = leftX + width * startFrac
    val dayRight = leftX + width * endFrac
    val dayRect = RectF(dayLeft, trackRect.top, dayRight, trackRect.bottom)

    val span = max(60, s.sunsetMin - s.sunriseMin).toFloat()
    fun toBarFrac(min: Float): Float = ((min - s.sunriseMin) / span).coerceIn(0f, 1f)
    var p12 = toBarFrac(12f * 60f)
    var p15 = toBarFrac(15f * 60f)
    if (p15 - p12 < 0.18f) {
      val mid = ((p12 + p15) / 2f).let { if (it <= 0.01f) 0.5f else it }
      p12 = (mid - 0.12f).coerceAtLeast(0.25f)
      p15 = (mid + 0.12f).coerceAtMost(0.80f)
    }
    p12 = p12.coerceIn(0.10f, 0.72f)
    p15 = p15.coerceIn(p12 + 0.12f, 0.88f)
    val pMid = (p12 + p15) / 2f
    val pMorning = (p12 * 0.48f).coerceIn(0.03f, p12 - 0.02f)
    val pEvening = (p15 + (1f - p15) * 0.5f).coerceIn(p15 + 0.02f, 0.97f)

    val sunBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        dayLeft,
        trackCy,
        dayRight,
        trackCy,
        intArrayOf(
          Color.parseColor("#FF6A1A"),
          Color.parseColor("#FF9B2E"),
          Color.parseColor("#FFE000"),
          Color.parseColor("#FFF36B"),
          Color.parseColor("#FFD900"),
          Color.parseColor("#FF8A24"),
          Color.parseColor("#FF5A1F"),
        ),
        floatArrayOf(0f, pMorning, p12, pMid, p15, pEvening, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawRoundRect(dayRect, trackRadius, trackRadius, sunBarPaint)

    // Current-time marker orb
    val nowFrac = (s.dayPct / 100f).coerceIn(0.02f, 0.98f)
    val markerCx = leftX + width * nowFrac
    val markerR = (trackWrapH * 0.48f).coerceIn(6.5f, 10.5f)

    val haloColor = if (s.isNight) palette.primary else palette.tertiary
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        markerCx,
        trackCy,
        markerR * 2.1f,
        intArrayOf(haloColor.withAlphaFraction(if (s.isNight) 0.45f else 0.65f), Color.TRANSPARENT),
        floatArrayOf(0.25f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawCircle(markerCx, trackCy, markerR * 2.1f, haloPaint)

    val orbFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (s.isNight) palette.surfaceContainerLowest.withAlphaFraction(0.92f)
      else palette.tertiaryContainer.withAlphaFraction(0.90f)
    }
    val orbStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 1.2f
      color = if (s.isNight) palette.primary.withAlphaFraction(0.55f)
      else palette.tertiary.withAlphaFraction(0.85f)
    }
    canvas.drawCircle(markerCx, trackCy, markerR, orbFill)
    canvas.drawCircle(markerCx, trackCy, markerR, orbStroke)

    WidgetVectorIcons.drawMarkerIcon(canvas, isNight = s.isNight, cx = markerCx, cy = trackCy, size = markerR * 1.68f)
  }

  private fun resolveAqiColors(aqi: Int, palette: WidgetPalette): Pair<Int, Int> = when {
    aqi <= 50 -> palette.primaryContainer to palette.onPrimaryContainer
    aqi <= 100 -> palette.tertiaryContainer to palette.onTertiaryContainer
    aqi <= 150 -> blendArgb(palette.tertiaryContainer, palette.error, 0.28f) to palette.onSurface
    else -> palette.errorContainer to palette.onErrorContainer
  }

  private fun drawPill(canvas: Canvas, rect: RectF, fillColor: Int, strokeColor: Int) {
    val r = rect.height() / 2f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 0.9f
      color = strokeColor
    }
    canvas.drawRoundRect(rect, r, r, fill)
    canvas.drawRoundRect(rect, r, r, stroke)
  }

  private fun bodyPaint(
    context: Context,
    config: WidgetConfig,
    size: Float,
    weight: Int,
    color: Int,
  ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.textSize = size
    this.color = color
    WidgetTypefaceCache.apply(this, context, config.bodyFont, weight)
  }

  private fun drawCenteredText(canvas: Canvas, text: String, x: Float, centerY: Float, paint: Paint) {
    val fm = paint.fontMetrics
    val baseline = centerY - (fm.ascent + fm.descent) / 2f
    canvas.drawText(text, x, baseline, paint)
  }

  private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
    if (maxWidth <= 4f) return ""
    if (paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    val ellW = paint.measureText(ellipsis)
    var end = text.length
    while (end > 1 && paint.measureText(text, 0, end) + ellW > maxWidth) {
      end--
    }
    return text.substring(0, end).trimEnd() + ellipsis
  }

  private fun clamp(value: Float, minVal: Float, maxVal: Float): Float =
    value.coerceIn(minVal, maxVal)
}
