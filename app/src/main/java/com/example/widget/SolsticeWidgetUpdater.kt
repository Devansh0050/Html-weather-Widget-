package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.WeatherFetchResult
import com.example.data.WeatherRepository
import com.example.data.WidgetPreferencesRepository
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.model.WidgetTapAction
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
    val rv = RemoteViews(context.packageName, R.layout.widget_solstice)
    val bitmap = WidgetCanvasRenderer.renderBitmap(
      context = context,
      widthDp = widthDp,
      heightDp = heightDp,
      config = config,
      weather = weather,
      nowMillis = nowMillis,
    )
    rv.setImageViewBitmap(R.id.widget_image, bitmap)
    rv.setOnClickPendingIntent(R.id.widget_root, clickIntent)
    return rv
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
