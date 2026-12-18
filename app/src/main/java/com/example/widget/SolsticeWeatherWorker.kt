package com.example.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class SolsticeWeatherWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    if (!SolsticeWidgetUpdater.hasActiveWidgets(applicationContext)) {
      SolsticeWidgetScheduler.cancelAll(applicationContext)
      return Result.success()
    }
    val ok = SolsticeWidgetUpdater.updateAllWidgets(
      context = applicationContext,
      fetchWeather = true,
      forceRefresh = true,
    )
    return if (ok || runAttemptCount >= 2) Result.success() else Result.retry()
  }
}
