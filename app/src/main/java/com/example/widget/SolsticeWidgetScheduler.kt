package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object SolsticeWidgetScheduler {
  private const val UNIQUE_WEATHER_WORK = "solstice_periodic_weather_sync"
  private const val REQ_CLOCK_TICK = 4101
  private const val REQ_FAST_WEATHER = 4102

  fun schedulePeriodicWeather(context: Context, intervalMinutes: Int) {
    val appCtx = context.applicationContext
    if (!SolsticeWidgetUpdater.hasActiveWidgets(appCtx)) {
      cancelAll(appCtx)
      return
    }

    val safeWorkMinutes = intervalMinutes.coerceAtLeast(15).toLong()
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

    val request = PeriodicWorkRequestBuilder<SolsticeWeatherWorker>(
      safeWorkMinutes,
      TimeUnit.MINUTES,
      (safeWorkMinutes / 4L).coerceAtLeast(5L),
      TimeUnit.MINUTES,
    )
      .setConstraints(constraints)
      .build()

    WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
      UNIQUE_WEATHER_WORK,
      ExistingPeriodicWorkPolicy.UPDATE,
      request,
    )

    // Optional shorter active refresh alarm (inexact, no special permission required)
    val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val fastPi = fastWeatherPendingIntent(appCtx)
    alarmManager.cancel(fastPi)
    if (intervalMinutes in 1..14) {
      val triggerAt = System.currentTimeMillis() + intervalMinutes * 60_000L
      runCatching {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, fastPi)
      }
    }
  }

  fun scheduleNextClockTick(context: Context) {
    val appCtx = context.applicationContext
    val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val pi = clockTickPendingIntent(appCtx)
    alarmManager.cancel(pi)

    if (!SolsticeWidgetUpdater.hasActiveWidgets(appCtx)) return

    // Native TextClock stays synced with the status bar with zero wakeups;
    // refresh the rendered solar day-progress bar roughly every 10 minutes.
    val nextSolarTick = System.currentTimeMillis() + 10L * 60_000L
    runCatching {
      alarmManager.setWindow(AlarmManager.RTC, nextSolarTick, 60_000L, pi)
    }.onFailure {
      runCatching {
        alarmManager.set(AlarmManager.RTC, nextSolarTick, pi)
      }
    }
  }

  fun cancelAll(context: Context) {
    val appCtx = context.applicationContext
    runCatching { WorkManager.getInstance(appCtx).cancelUniqueWork(UNIQUE_WEATHER_WORK) }
    val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    runCatching { alarmManager.cancel(clockTickPendingIntent(appCtx)) }
    runCatching { alarmManager.cancel(fastWeatherPendingIntent(appCtx)) }
  }

  private fun clockTickPendingIntent(context: Context): PendingIntent {
    val intent = Intent(context, SolsticeWidgetProvider::class.java).apply {
      action = SolsticeWidgetProvider.ACTION_CLOCK_TICK
    }
    return PendingIntent.getBroadcast(
      context,
      REQ_CLOCK_TICK,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun fastWeatherPendingIntent(context: Context): PendingIntent {
    val intent = Intent(context, SolsticeWidgetProvider::class.java).apply {
      action = SolsticeWidgetProvider.ACTION_FAST_WEATHER_SYNC
    }
    return PendingIntent.getBroadcast(
      context,
      REQ_FAST_WEATHER,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}
