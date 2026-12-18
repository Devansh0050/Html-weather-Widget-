package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.data.WidgetPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SolsticeWidgetProvider : AppWidgetProvider() {
  companion object {
    const val ACTION_MANUAL_REFRESH = "com.aistudio.solsticeweather.ACTION_MANUAL_REFRESH"
    const val ACTION_CLOCK_TICK = "com.aistudio.solsticeweather.ACTION_CLOCK_TICK"
    const val ACTION_FAST_WEATHER_SYNC = "com.aistudio.solsticeweather.ACTION_FAST_WEATHER_SYNC"
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    val action = intent.action ?: return
    val appCtx = context.applicationContext

    when (action) {
      ACTION_MANUAL_REFRESH -> {
        val widgetId = intent.getIntExtra(
          AppWidgetManager.EXTRA_APPWIDGET_ID,
          AppWidgetManager.INVALID_APPWIDGET_ID
        )
        runAsync {
          if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            SolsticeWidgetUpdater.updateWidget(
              context = appCtx,
              appWidgetId = widgetId,
              fetchWeather = true,
              forceRefresh = true,
            )
          } else {
            SolsticeWidgetUpdater.updateAllWidgets(
              context = appCtx,
              fetchWeather = true,
              forceRefresh = true,
            )
          }
        }
      }
      ACTION_FAST_WEATHER_SYNC -> {
        runAsync {
          SolsticeWidgetUpdater.updateAllWidgets(
            context = appCtx,
            fetchWeather = true,
            forceRefresh = true,
          )
        }
      }
      ACTION_CLOCK_TICK,
      Intent.ACTION_TIME_CHANGED,
      Intent.ACTION_TIMEZONE_CHANGED,
      Intent.ACTION_DATE_CHANGED,
      Intent.ACTION_LOCALE_CHANGED -> {
        runAsync {
          SolsticeWidgetUpdater.updateAllWidgets(
            context = appCtx,
            fetchWeather = false,
          )
        }
      }
      Intent.ACTION_BOOT_COMPLETED -> {
        runAsync {
          SolsticeWidgetUpdater.updateAllWidgets(
            context = appCtx,
            fetchWeather = true,
            forceRefresh = false,
          )
        }
      }
    }
  }

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val appCtx = context.applicationContext
    runAsync {
      // Paint immediately with cached weather + live clock so widget is never empty
      for (id in appWidgetIds) {
        SolsticeWidgetUpdater.updateWidget(context = appCtx, appWidgetId = id, fetchWeather = false)
      }
      // Then refresh weather if stale
      SolsticeWidgetUpdater.updateAllWidgets(context = appCtx, fetchWeather = true, forceRefresh = false)
    }
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    val appCtx = context.applicationContext
    runAsync {
      SolsticeWidgetUpdater.updateWidget(
        context = appCtx,
        appWidgetId = appWidgetId,
        optionsOverride = newOptions,
        fetchWeather = false,
      )
    }
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    val appCtx = context.applicationContext
    runAsync {
      val prefs = WidgetPreferencesRepository(appCtx)
      for (id in appWidgetIds) {
        prefs.deleteWidgetConfig(id)
      }
    }
  }

  override fun onDisabled(context: Context) {
    SolsticeWidgetScheduler.cancelAll(context.applicationContext)
  }

  private fun runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        block()
      } catch (_: Exception) {
        // Prevent uncaught receiver crash on launcher wake
      } finally {
        runCatching { pending.finish() }
      }
    }
  }
}
