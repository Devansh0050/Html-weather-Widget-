package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.WeatherFetchResult
import com.example.data.WeatherRepository
import com.example.data.WidgetPreferencesRepository
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.model.WidgetFont
import com.example.model.WidgetTapAction
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SolsticeWidgetUpdater {
  private const val DEFAULT_WIDTH_DP = 320f
  private const val DEFAULT_HEIGHT_DP = 164f

  fun getActiveWidgetIds(context: Context): IntArray {
    val manager = AppWidgetManager.getInstance(context.applicationContext) ?: return intArrayOf()
    val component = ComponentName(context.applicationContext, SolsticeWidgetProvider::class.java)
    return manager.getAppWidgetIds(component) ?: intArrayOf()
  }

  fun hasActiveWidgets(context: Context): Boolean = getActiveWidgetIds(context).isNotEmpty()

  suspend fun updateAllWidgets(
    context: Context,
    fetchWeather: Boolean = false,
    forceRefresh: Boolean = false,
  ): Boolean = withContext(Dispatchers.IO) {
    val appCtx = context.applicationContext
    val ids = getActiveWidgetIds(appCtx)
    if (ids.isEmpty()) return@withContext true

    val prefs = WidgetPreferencesRepository(appCtx)
    val repo = WeatherRepository(prefs)
    val defaultConfig = prefs.getConfig()
    var weather = prefs.getCachedWeather()
    var minInterval = defaultConfig.refreshIntervalMinutes
    var syncOk = true

    if (fetchWeather) {
      when (val result = repo.fetchWeather(defaultConfig, forceRefresh = forceRefresh)) {
        is WeatherFetchResult.Success -> weather = result.data
        is WeatherFetchResult.Failure -> {
          weather = result.cached ?: weather
          syncOk = false
        }
      }
    }

    val manager = AppWidgetManager.getInstance(appCtx) ?: return@withContext syncOk
    for (id in ids) {
      val cfg = prefs.getConfig(id)
      minInterval = minOf(minInterval, cfg.refreshIntervalMinutes)
      val options = manager.getAppWidgetOptions(id)
      val rv = buildRemoteViews(appCtx, id, options, cfg, weather)
      manager.updateAppWidget(id, rv)
    }

    SolsticeWidgetScheduler.schedulePeriodicWeather(appCtx, minInterval)
    SolsticeWidgetScheduler.scheduleNextClockTick(appCtx)
    syncOk
  }

  suspend fun updateWidget(
    context: Context,
    appWidgetId: Int,
    optionsOverride: Bundle? = null,
    configOverride: WidgetConfig? = null,
    weatherOverride: WeatherData? = null,
    fetchWeather: Boolean = false,
    forceRefresh: Boolean = false,
  ) = withContext(Dispatchers.IO) {
    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return@withContext
    val appCtx = context.applicationContext
    val manager = AppWidgetManager.getInstance(appCtx) ?: return@withContext
    val prefs = WidgetPreferencesRepository(appCtx)
    val config = configOverride ?: prefs.getConfig(appWidgetId)
    var weather = weatherOverride ?: prefs.getCachedWeather()

    if (fetchWeather) {
      val repo = WeatherRepository(prefs)
      when (val result = repo.fetchWeather(config, forceRefresh = forceRefresh)) {
        is WeatherFetchResult.Success -> weather = result.data
        is WeatherFetchResult.Failure -> weather = result.cached ?: weather
      }
    }

    val options = optionsOverride ?: manager.getAppWidgetOptions(appWidgetId)
    val rv = buildRemoteViews(appCtx, appWidgetId, options, config, weather)
    manager.updateAppWidget(appWidgetId, rv)
    SolsticeWidgetScheduler.schedulePeriodicWeather(appCtx, config.refreshIntervalMinutes)
    SolsticeWidgetScheduler.scheduleNextClockTick(appCtx)
  }

  @Suppress("DEPRECATION")
  private fun buildRemoteViews(
    context: Context,
    appWidgetId: Int,
    options: Bundle,
    config: WidgetConfig,
    weather: WeatherData?,
  ): RemoteViews {
    val now = System.currentTimeMillis()
    val clickIntent = buildClickPendingIntent(context, appWidgetId, config.tapAction)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val sizes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
      } else {
        options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
      }
      if (!sizes.isNullOrEmpty()) {
        val trimmed = sizes.distinctBy { "${it.width.toInt()}x${it.height.toInt()}" }.take(3)
        val mapping = linkedMapOf<SizeF, RemoteViews>()
        for (size in trimmed) {
          val w = if (size.width > 10f) size.width else DEFAULT_WIDTH_DP
          val h = if (size.height > 10f) size.height else DEFAULT_HEIGHT_DP
          mapping[size] = createSingleRemoteView(context, w, h, config, weather, now, clickIntent)
        }
        return RemoteViews(mapping)
      }
    }

    val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, DEFAULT_WIDTH_DP.toInt()).toFloat()
    val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, DEFAULT_HEIGHT_DP.toInt()).toFloat()
    val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW.toInt()).toFloat()
    val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, maxH.toInt()).toFloat()

    val portW = if (minW > 10f) minW else DEFAULT_WIDTH_DP
    val portH = if (maxH > 10f) maxH else DEFAULT_HEIGHT_DP
    val landW = if (maxW > 10f) maxW else portW
    val landH = if (minH > 10f) minH else portH

    val portrait = createSingleRemoteView(context, portW, portH, config, weather, now, clickIntent)
    if (kotlin.math.abs(portW - landW) < 4f && kotlin.math.abs(portH - landH) < 4f) {
      return portrait
    }
    val landscape = createSingleRemoteView(context, landW, landH, config, weather, now, clickIntent)
    return RemoteViews(landscape, portrait)
  }

  private fun createSingleRemoteView(
    context: Context,
    widthDp: Float,
    heightDp: Float,
    config: WidgetConfig,
    weather: WeatherData?,
    nowMillis: Long,
    clickIntent: PendingIntent,
  ): RemoteViews {
    val rv = RemoteViews(context.packageName, layoutForFont(config.clockFont))
    val result = WidgetCanvasRenderer.renderWidget(
      context = context,
      widthDp = widthDp,
      heightDp = heightDp,
      config = config,
      weather = weather,
      nowMillis = nowMillis,
    )
    rv.setImageViewBitmap(R.id.widget_image, result.bitmap)
    applyClockOverlay(context, rv, result.clockSpec)
    rv.setOnClickPendingIntent(R.id.widget_root, clickIntent)
    return rv
  }

  private fun layoutForFont(font: WidgetFont): Int = when (font) {
    WidgetFont.ANTON -> R.layout.widget_solstice_anton
    WidgetFont.OUTFIT -> R.layout.widget_solstice_outfit
    WidgetFont.BEBAS_NEUE -> R.layout.widget_solstice_bebas_neue
    WidgetFont.SPACE_GROTESK -> R.layout.widget_solstice_space_grotesk
    WidgetFont.SYNE -> R.layout.widget_solstice_syne
    WidgetFont.JETBRAINS_MONO -> R.layout.widget_solstice_jetbrains_mono
    WidgetFont.PLUS_JAKARTA_SANS -> R.layout.widget_solstice_plus_jakarta_sans
    WidgetFont.DM_SANS -> R.layout.widget_solstice_dm_sans
    WidgetFont.INTER -> R.layout.widget_solstice_inter
  }

  private fun applyClockOverlay(
    context: Context,
    rv: RemoteViews,
    spec: ClockOverlaySpec?,
  ) {
    if (spec == null || !spec.visible) {
      rv.setViewVisibility(R.id.widget_clock_slot, View.GONE)
      return
    }
    val density = context.resources.displayMetrics.density
    fun dpToPx(dp: Float): Int = (dp * density).roundToInt().coerceAtLeast(0)

    rv.setViewVisibility(R.id.widget_clock_slot, View.VISIBLE)
    rv.setViewPadding(
      R.id.widget_clock_slot,
      dpToPx(spec.slotPadLeftDp),
      dpToPx(spec.slotPadTopDp),
      dpToPx(spec.slotPadRightDp),
      dpToPx(spec.slotPadBottomDp),
    )

    val hourFormat = if (spec.use24Hour) "HH" else "h"
    rv.setCharSequence(R.id.clock_hour, "setFormat12Hour", hourFormat)
    rv.setCharSequence(R.id.clock_hour, "setFormat24Hour", hourFormat)
    rv.setString(R.id.clock_hour, "setTimeZone", spec.timeZoneId)
    rv.setTextViewTextSize(R.id.clock_hour, TypedValue.COMPLEX_UNIT_DIP, spec.clockSizeDp)
    rv.setTextColor(R.id.clock_hour, spec.hourColor)

    rv.setTextViewTextSize(R.id.clock_colon, TypedValue.COMPLEX_UNIT_DIP, spec.clockSizeDp)
    rv.setTextColor(R.id.clock_colon, spec.colonColor)
    val colonMarginPx = dpToPx(spec.colonMarginDp)
    rv.setViewPadding(
      R.id.clock_colon,
      colonMarginPx,
      0,
      colonMarginPx,
      dpToPx(spec.colonLiftDp),
    )

    rv.setCharSequence(R.id.clock_minute, "setFormat12Hour", "mm")
    rv.setCharSequence(R.id.clock_minute, "setFormat24Hour", "mm")
    rv.setString(R.id.clock_minute, "setTimeZone", spec.timeZoneId)
    rv.setTextViewTextSize(R.id.clock_minute, TypedValue.COMPLEX_UNIT_DIP, spec.clockSizeDp)
    rv.setTextColor(R.id.clock_minute, spec.minuteColor)

    if (spec.showPeriod) {
      rv.setViewVisibility(R.id.clock_period, View.VISIBLE)
      rv.setCharSequence(R.id.clock_period, "setFormat12Hour", "a")
      rv.setCharSequence(R.id.clock_period, "setFormat24Hour", "a")
      rv.setString(R.id.clock_period, "setTimeZone", spec.timeZoneId)
      rv.setTextViewTextSize(R.id.clock_period, TypedValue.COMPLEX_UNIT_DIP, spec.periodSizeDp)
      rv.setTextColor(R.id.clock_period, spec.periodColor)
      rv.setViewPadding(
        R.id.clock_period,
        dpToPx(spec.periodGapDp),
        0,
        0,
        dpToPx(spec.periodLiftDp),
      )
    } else {
      rv.setViewVisibility(R.id.clock_period, View.GONE)
    }

    val metaFormat = when {
      spec.showWeekday && spec.showDate -> "EEEE' · 'MMM d"
      spec.showWeekday -> "EEEE"
      spec.showDate -> "MMM d"
      else -> null
    }
    if (metaFormat != null) {
      rv.setViewVisibility(R.id.clock_meta, View.VISIBLE)
      rv.setCharSequence(R.id.clock_meta, "setFormat12Hour", metaFormat)
      rv.setCharSequence(R.id.clock_meta, "setFormat24Hour", metaFormat)
      rv.setString(R.id.clock_meta, "setTimeZone", spec.timeZoneId)
      rv.setTextViewTextSize(R.id.clock_meta, TypedValue.COMPLEX_UNIT_DIP, spec.metaSizeDp)
      rv.setTextColor(R.id.clock_meta, spec.metaColor)
      rv.setViewPadding(R.id.clock_meta, 0, dpToPx(spec.metaGapDp), 0, 0)
    } else {
      rv.setViewVisibility(R.id.clock_meta, View.GONE)
    }
  }

  private fun buildClickPendingIntent(
    context: Context,
    appWidgetId: Int,
    tapAction: WidgetTapAction,
  ): PendingIntent {
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return when (tapAction) {
      WidgetTapAction.REFRESH -> {
        val intent = Intent(context, SolsticeWidgetProvider::class.java).apply {
          action = SolsticeWidgetProvider.ACTION_MANUAL_REFRESH
          putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        PendingIntent.getBroadcast(context, 1000 + appWidgetId, intent, flags)
      }
      WidgetTapAction.CUSTOMIZE -> {
        val intent = Intent(context, MainActivity::class.java).apply {
          action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
          putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        PendingIntent.getActivity(context, 2000 + appWidgetId, intent, flags)
      }
    }
  }
}
