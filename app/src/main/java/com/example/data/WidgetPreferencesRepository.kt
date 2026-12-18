package com.example.data

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ResolvedLocation
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.solsticeDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "solstice_widget_prefs"
)

class WidgetPreferencesRepository(context: Context) {
  private val dataStore = context.applicationContext.solsticeDataStore

  private val defaultConfigKey = stringPreferencesKey("widget_config_default")
  private val weatherCacheKey = stringPreferencesKey("weather_cache_v1")
  private val locationCacheKey = stringPreferencesKey("location_cache_v1")
  private val wallpaperPresetKey = stringPreferencesKey("preview_wallpaper_preset")
  private val wallpaperUriKey = stringPreferencesKey("preview_wallpaper_uri")

  private fun widgetConfigKey(appWidgetId: Int) =
    stringPreferencesKey("widget_config_$appWidgetId")

  fun observeConfig(appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID): Flow<WidgetConfig> =
    dataStore.data.map { prefs ->
      val specific = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        prefs[widgetConfigKey(appWidgetId)]
      } else null
      WidgetConfig.fromJson(specific ?: prefs[defaultConfigKey])
    }

  suspend fun getConfig(appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID): WidgetConfig {
    val prefs = dataStore.data.first()
    val specific = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
      prefs[widgetConfigKey(appWidgetId)]
    } else null
    return WidgetConfig.fromJson(specific ?: prefs[defaultConfigKey])
  }

  suspend fun saveConfig(
    config: WidgetConfig,
    appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
  ) {
    val encoded = config.toJson()
    dataStore.edit { prefs ->
      if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        prefs[widgetConfigKey(appWidgetId)] = encoded
      } else {
        prefs[defaultConfigKey] = encoded
      }
    }
  }

  suspend fun deleteWidgetConfig(appWidgetId: Int) {
    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
    dataStore.edit { prefs ->
      prefs.remove(widgetConfigKey(appWidgetId))
    }
  }

  fun observeWeather(): Flow<WeatherData?> =
    dataStore.data.map { prefs -> WeatherData.fromJson(prefs[weatherCacheKey]) }

  suspend fun getCachedWeather(): WeatherData? =
    WeatherData.fromJson(dataStore.data.first()[weatherCacheKey])

  suspend fun saveWeather(weather: WeatherData) {
    dataStore.edit { prefs ->
      prefs[weatherCacheKey] = weather.toJson()
    }
  }

  suspend fun getCachedLocation(): ResolvedLocation? =
    ResolvedLocation.fromJson(dataStore.data.first()[locationCacheKey])

  suspend fun saveLocation(location: ResolvedLocation) {
    dataStore.edit { prefs ->
      prefs[locationCacheKey] = location.toJson()
    }
  }

  fun observeWallpaperPreset(): Flow<String> =
    dataStore.data.map { prefs -> prefs[wallpaperPresetKey] ?: "forest" }

  fun observeWallpaperUri(): Flow<String?> =
    dataStore.data.map { prefs -> prefs[wallpaperUriKey] }

  suspend fun saveWallpaperPreset(presetId: String) {
    dataStore.edit { prefs ->
      prefs[wallpaperPresetKey] = presetId
      prefs.remove(wallpaperUriKey)
    }
  }

  suspend fun saveWallpaperUri(uri: String?) {
    dataStore.edit { prefs ->
      if (uri.isNullOrBlank()) prefs.remove(wallpaperUriKey)
      else prefs[wallpaperUriKey] = uri
    }
  }
}
