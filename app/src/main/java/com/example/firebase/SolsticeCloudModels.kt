package com.example.firebase

import androidx.annotation.Keep
import com.example.model.AppearanceMode
import com.example.model.LocationMode
import com.example.model.RefreshInterval
import com.example.model.TemperatureUnit
import com.example.model.WidgetConfig
import com.example.model.WidgetFont
import com.example.model.WidgetTapAction
import com.example.model.WidgetThemePreset
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val MAX_PRESET_NAME_LENGTH = 40
const val MAX_DISPLAY_NAME_LENGTH = 80
const val MAX_PHOTO_URL_LENGTH = 1024
const val MAX_CITY_NAME_LENGTH = 100
const val MAX_TIMEZONE_LENGTH = 80

sealed interface CloudUiState<out T> {
  data object Loading : CloudUiState<Nothing>
  data class Success<T>(val data: T) : CloudUiState<T>
  data class Error(val message: String) : CloudUiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedPreset(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val settings: Map<String, Any?> = emptyMap(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toWidgetConfig(): WidgetConfig = widgetConfigFromFirestoreMap(settings)
}

data class RemoteConfigSnapshot(
  val exists: Boolean,
  val config: WidgetConfig?,
  val updatedAt: Timestamp?,
  val hasPendingWrites: Boolean,
)

/**
 * Serializes [WidgetConfig] into a native Firestore map (no JSON strings, no null optional values).
 * Numeric bounds are coerced in Double precision so Float widening (e.g. 1.35f -> 1.3500000238)
 * never exceeds firestore.rules limits.
 */
fun WidgetConfig.toFirestoreMap(): Map<String, Any> = buildMap {
  put("appearanceMode", appearanceMode.id)
  put("themePreset", themePreset.id)
  put("backgroundOpacity", backgroundOpacity.toDouble().takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.42)
  put("hasCustomOpacity", hasCustomOpacity)
  put("borderOpacity", borderOpacity.toDouble().takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.90)
  put("cornerRadiusDp", cornerRadiusDp.toDouble().takeIf { it.isFinite() }?.coerceIn(0.0, 44.0) ?: 28.0)
  put("ambientGlow", ambientGlow)
  put("textShadow", textShadow)
  put("clockFont", clockFont.id)
  put("bodyFont", bodyFont.id)
  put("clockScale", clockScale.toDouble().takeIf { it.isFinite() }?.coerceIn(0.75, 1.35) ?: 1.0)
  put("twoToneClock", twoToneClock)
  put("use24Hour", use24Hour)
  put("showClock", showClock)
  put("showWeekday", showWeekday)
  put("showDate", showDate)
  put("showCondition", showCondition)
  put("showWeatherIcon", showWeatherIcon)
  put("showAqi", showAqi)
  put("showHighLow", showHighLow)
  put("showCity", showCity)
  put("showSolarTrack", showSolarTrack)
  put("showSunTimes", showSunTimes)
  put("showDayProgress", showDayProgress)
  put("temperatureUnit", temperatureUnit.id)
  put("tapAction", tapAction.id)
  put("refreshIntervalMinutes", RefreshInterval.fromMinutes(refreshIntervalMinutes).minutes)
  put("locationMode", locationMode.id)

  val safeLat = customLat?.takeIf { it.isFinite() }?.coerceIn(-90.0, 90.0)
  val safeLon = customLon?.takeIf { it.isFinite() }?.coerceIn(-180.0, 180.0)
  val safeCity = customCityName?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_CITY_NAME_LENGTH)
  val safeTz = customTimeZone?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TIMEZONE_LENGTH)

  if (safeLat != null) put("customLat", safeLat)
  if (safeLon != null) put("customLon", safeLon)
  if (safeCity != null) put("customCityName", safeCity)
  if (safeTz != null) put("customTimeZone", safeTz)
}

fun widgetConfigFromFirestoreMap(raw: Map<*, *>?): WidgetConfig {
  val d = WidgetConfig()
  if (raw == null) return d

  fun str(key: String): String? = raw[key] as? String
  fun bool(key: String, fallback: Boolean): Boolean = (raw[key] as? Boolean) ?: fallback
  fun flt(key: String, fallback: Float): Float = (raw[key] as? Number)?.toFloat() ?: fallback
  fun dbl(key: String): Double? = (raw[key] as? Number)?.toDouble()?.takeIf { it.isFinite() }
  fun intVal(key: String, fallback: Int): Int = (raw[key] as? Number)?.toInt() ?: fallback

  return WidgetConfig(
    appearanceMode = AppearanceMode.fromId(str("appearanceMode")),
    themePreset = WidgetThemePreset.fromId(str("themePreset")),
    backgroundOpacity = flt("backgroundOpacity", d.backgroundOpacity).coerceIn(0f, 1f),
    hasCustomOpacity = bool("hasCustomOpacity", d.hasCustomOpacity),
    borderOpacity = flt("borderOpacity", d.borderOpacity).coerceIn(0f, 1f),
    cornerRadiusDp = flt("cornerRadiusDp", d.cornerRadiusDp).coerceIn(0f, 44f),
    ambientGlow = bool("ambientGlow", d.ambientGlow),
    textShadow = bool("textShadow", d.textShadow),
    clockFont = WidgetFont.fromId(str("clockFont"), d.clockFont),
    bodyFont = WidgetFont.fromId(str("bodyFont"), d.bodyFont),
    clockScale = flt("clockScale", d.clockScale).coerceIn(0.75f, 1.35f),
    twoToneClock = bool("twoToneClock", d.twoToneClock),
    use24Hour = bool("use24Hour", d.use24Hour),
    showClock = bool("showClock", d.showClock),
    showWeekday = bool("showWeekday", d.showWeekday),
    showDate = bool("showDate", d.showDate),
    showCondition = bool("showCondition", d.showCondition),
    showWeatherIcon = bool("showWeatherIcon", d.showWeatherIcon),
    showAqi = bool("showAqi", d.showAqi),
    showHighLow = bool("showHighLow", d.showHighLow),
    showCity = bool("showCity", d.showCity),
    showSolarTrack = bool("showSolarTrack", d.showSolarTrack),
    showSunTimes = bool("showSunTimes", d.showSunTimes),
    showDayProgress = bool("showDayProgress", d.showDayProgress),
    temperatureUnit = TemperatureUnit.fromId(str("temperatureUnit")),
    tapAction = WidgetTapAction.fromId(str("tapAction")),
    refreshIntervalMinutes = RefreshInterval.fromMinutes(intVal("refreshIntervalMinutes", d.refreshIntervalMinutes)).minutes,
    locationMode = LocationMode.fromId(str("locationMode")),
    customLat = dbl("customLat")?.coerceIn(-90.0, 90.0),
    customLon = dbl("customLon")?.coerceIn(-180.0, 180.0),
    customCityName = str("customCityName")?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_CITY_NAME_LENGTH),
    customTimeZone = str("customTimeZone")?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TIMEZONE_LENGTH),
  )
}
