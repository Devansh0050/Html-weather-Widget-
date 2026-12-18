package com.example.model

import androidx.annotation.FontRes
import com.example.R
import org.json.JSONObject

enum class AppearanceMode(val id: String) {
  AUTO("auto"),
  DARK("dark"),
  LIGHT("light");

  companion object {
    fun fromId(id: String?): AppearanceMode = entries.firstOrNull { it.id == id } ?: AUTO
  }
}

enum class WidgetThemePreset(val id: String, val displayName: String) {
  DYNAMIC("dynamic", "Material You"),
  OBSIDIAN_MINT("obsidian_mint", "Obsidian Mint"),
  SOLAR_AMBER("solar_amber", "Solar Amber"),
  NORDIC_FROST("nordic_frost", "Nordic Frost"),
  ROSE_QUARTZ("rose_quartz", "Rose Quartz"),
  SAGE_MIST("sage_mist", "Sage Mist"),
  COBALT_INDIGO("cobalt_indigo", "Cobalt Indigo"),
  MONOCHROME("monochrome", "Monochrome");

  companion object {
    fun fromId(id: String?): WidgetThemePreset = entries.firstOrNull { it.id == id } ?: OBSIDIAN_MINT
  }
}

enum class WidgetFont(
  val id: String,
  val displayName: String,
  val subtitle: String,
  @param:FontRes val resId: Int,
  val allowBody: Boolean,
  val clockScaleBoost: Float,
  val clockTrackingEm: Float,
  val defaultWeight: Int,
) {
  ANTON(
    id = "anton",
    displayName = "Anton",
    subtitle = "Pixel Lock",
    resId = R.font.anton,
    allowBody = false,
    clockScaleBoost = 1.08f,
    clockTrackingEm = 0.018f,
    defaultWeight = 400,
  ),
  OUTFIT(
    id = "outfit",
    displayName = "Outfit",
    subtitle = "Geometric",
    resId = R.font.outfit,
    allowBody = true,
    clockScaleBoost = 0.98f,
    clockTrackingEm = -0.025f,
    defaultWeight = 800,
  ),
  BEBAS_NEUE(
    id = "bebas_neue",
    displayName = "Bebas Neue",
    subtitle = "Tall Display",
    resId = R.font.bebas_neue,
    allowBody = false,
    clockScaleBoost = 1.18f,
    clockTrackingEm = 0.03f,
    defaultWeight = 400,
  ),
  SPACE_GROTESK(
    id = "space_grotesk",
    displayName = "Space Grotesk",
    subtitle = "Editorial",
    resId = R.font.space_grotesk,
    allowBody = true,
    clockScaleBoost = 0.96f,
    clockTrackingEm = -0.03f,
    defaultWeight = 700,
  ),
  SYNE(
    id = "syne",
    displayName = "Syne",
    subtitle = "Expressive",
    resId = R.font.syne,
    allowBody = false,
    clockScaleBoost = 0.92f,
    clockTrackingEm = -0.03f,
    defaultWeight = 800,
  ),
  JETBRAINS_MONO(
    id = "jetbrains_mono",
    displayName = "JetBrains Mono",
    subtitle = "Precision",
    resId = R.font.jetbrains_mono,
    allowBody = true,
    clockScaleBoost = 0.88f,
    clockTrackingEm = -0.03f,
    defaultWeight = 700,
  ),
  PLUS_JAKARTA_SANS(
    id = "plus_jakarta_sans",
    displayName = "Jakarta Sans",
    subtitle = "Soft Modern",
    resId = R.font.plus_jakarta_sans,
    allowBody = true,
    clockScaleBoost = 0.94f,
    clockTrackingEm = -0.025f,
    defaultWeight = 800,
  ),
  DM_SANS(
    id = "dm_sans",
    displayName = "DM Sans",
    subtitle = "Clean Sans",
    resId = R.font.dm_sans,
    allowBody = true,
    clockScaleBoost = 0.96f,
    clockTrackingEm = -0.025f,
    defaultWeight = 700,
  ),
  INTER(
    id = "inter",
    displayName = "Inter",
    subtitle = "Neutral UI",
    resId = R.font.inter,
    allowBody = true,
    clockScaleBoost = 0.95f,
    clockTrackingEm = -0.025f,
    defaultWeight = 800,
  );

  companion object {
    val bodyFonts: List<WidgetFont> = entries.filter { it.allowBody }

    fun fromId(id: String?, fallback: WidgetFont = ANTON): WidgetFont =
      entries.firstOrNull { it.id == id } ?: fallback
  }
}

enum class TemperatureUnit(val id: String, val symbol: String) {
  CELSIUS("c", "°C"),
  FAHRENHEIT("f", "°F");

  fun convert(celsius: Double): Int =
    if (this == FAHRENHEIT) Math.round((celsius * 9.0 / 5.0) + 32.0).toInt()
    else Math.round(celsius).toInt()

  companion object {
    fun fromId(id: String?): TemperatureUnit = entries.firstOrNull { it.id == id } ?: CELSIUS
  }
}

enum class WidgetTapAction(val id: String) {
  REFRESH("refresh"),
  CUSTOMIZE("customize");

  companion object {
    fun fromId(id: String?): WidgetTapAction = entries.firstOrNull { it.id == id } ?: REFRESH
  }
}

enum class LocationMode(val id: String) {
  AUTO_IP("auto_ip"),
  GPS("gps"),
  CUSTOM("custom");

  companion object {
    fun fromId(id: String?): LocationMode = entries.firstOrNull { it.id == id } ?: AUTO_IP
  }
}

enum class RefreshInterval(val minutes: Int, val label: String) {
  MIN_5(5, "5 min"),
  MIN_15(15, "15 min"),
  MIN_30(30, "30 min"),
  HOUR_1(60, "1 hr"),
  HOUR_2(120, "2 hr"),
  HOUR_6(360, "6 hr");

  companion object {
    fun fromMinutes(minutes: Int): RefreshInterval =
      entries.firstOrNull { it.minutes == minutes } ?: MIN_30
  }
}

data class WidgetConfig(
  val appearanceMode: AppearanceMode = AppearanceMode.AUTO,
  val themePreset: WidgetThemePreset = WidgetThemePreset.OBSIDIAN_MINT,
  val backgroundOpacity: Float = 0.42f,
  val hasCustomOpacity: Boolean = false,
  val borderOpacity: Float = 0.90f,
  val cornerRadiusDp: Float = 28f,
  val ambientGlow: Boolean = true,
  val textShadow: Boolean = true,
  val clockFont: WidgetFont = WidgetFont.ANTON,
  val bodyFont: WidgetFont = WidgetFont.PLUS_JAKARTA_SANS,
  val clockScale: Float = 1.0f,
  val twoToneClock: Boolean = true,
  val use24Hour: Boolean = false,
  val showClock: Boolean = true,
  val showWeekday: Boolean = true,
  val showDate: Boolean = false,
  val showCondition: Boolean = true,
  val showWeatherIcon: Boolean = true,
  val showAqi: Boolean = true,
  val showHighLow: Boolean = true,
  val showCity: Boolean = false,
  val showSolarTrack: Boolean = true,
  val showSunTimes: Boolean = true,
  val showDayProgress: Boolean = true,
  val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
  val tapAction: WidgetTapAction = WidgetTapAction.REFRESH,
  val refreshIntervalMinutes: Int = RefreshInterval.MIN_30.minutes,
  val locationMode: LocationMode = LocationMode.AUTO_IP,
  val customLat: Double? = null,
  val customLon: Double? = null,
  val customCityName: String? = null,
  val customTimeZone: String? = null,
) {
  fun effectiveOpacity(isDark: Boolean): Float {
    if (hasCustomOpacity) return backgroundOpacity.coerceIn(0f, 1f)
    return if (isDark) 0.46f else 0.78f
  }

  fun toJson(): String {
    val obj = JSONObject()
    obj.put("appearanceMode", appearanceMode.id)
    obj.put("themePreset", themePreset.id)
    obj.put("backgroundOpacity", backgroundOpacity.toDouble())
    obj.put("hasCustomOpacity", hasCustomOpacity)
    obj.put("borderOpacity", borderOpacity.toDouble())
    obj.put("cornerRadiusDp", cornerRadiusDp.toDouble())
    obj.put("ambientGlow", ambientGlow)
    obj.put("textShadow", textShadow)
    obj.put("clockFont", clockFont.id)
    obj.put("bodyFont", bodyFont.id)
    obj.put("clockScale", clockScale.toDouble())
    obj.put("twoToneClock", twoToneClock)
    obj.put("use24Hour", use24Hour)
    obj.put("showClock", showClock)
    obj.put("showWeekday", showWeekday)
    obj.put("showDate", showDate)
    obj.put("showCondition", showCondition)
    obj.put("showWeatherIcon", showWeatherIcon)
    obj.put("showAqi", showAqi)
    obj.put("showHighLow", showHighLow)
    obj.put("showCity", showCity)
    obj.put("showSolarTrack", showSolarTrack)
    obj.put("showSunTimes", showSunTimes)
    obj.put("showDayProgress", showDayProgress)
    obj.put("temperatureUnit", temperatureUnit.id)
    obj.put("tapAction", tapAction.id)
    obj.put("refreshIntervalMinutes", refreshIntervalMinutes)
    obj.put("locationMode", locationMode.id)
    if (customLat != null) obj.put("customLat", customLat)
    if (customLon != null) obj.put("customLon", customLon)
    if (customCityName != null) obj.put("customCityName", customCityName)
    if (customTimeZone != null) obj.put("customTimeZone", customTimeZone)
    return obj.toString()
  }

  companion object {
    fun fromJson(raw: String?): WidgetConfig {
      if (raw.isNullOrBlank()) return WidgetConfig()
      return try {
        val o = JSONObject(raw)
        val defaults = WidgetConfig()
        WidgetConfig(
          appearanceMode = AppearanceMode.fromId(o.optString("appearanceMode", defaults.appearanceMode.id)),
          themePreset = WidgetThemePreset.fromId(o.optString("themePreset", defaults.themePreset.id)),
          backgroundOpacity = o.optDouble("backgroundOpacity", defaults.backgroundOpacity.toDouble()).toFloat().coerceIn(0f, 1f),
          hasCustomOpacity = o.optBoolean("hasCustomOpacity", defaults.hasCustomOpacity),
          borderOpacity = o.optDouble("borderOpacity", defaults.borderOpacity.toDouble()).toFloat().coerceIn(0f, 1f),
          cornerRadiusDp = o.optDouble("cornerRadiusDp", defaults.cornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 44f),
          ambientGlow = o.optBoolean("ambientGlow", defaults.ambientGlow),
          textShadow = o.optBoolean("textShadow", defaults.textShadow),
          clockFont = WidgetFont.fromId(o.optString("clockFont", defaults.clockFont.id), defaults.clockFont),
          bodyFont = WidgetFont.fromId(o.optString("bodyFont", defaults.bodyFont.id), defaults.bodyFont),
          clockScale = o.optDouble("clockScale", defaults.clockScale.toDouble()).toFloat().coerceIn(0.75f, 1.35f),
          twoToneClock = o.optBoolean("twoToneClock", defaults.twoToneClock),
          use24Hour = o.optBoolean("use24Hour", defaults.use24Hour),
          showClock = o.optBoolean("showClock", defaults.showClock),
          showWeekday = o.optBoolean("showWeekday", defaults.showWeekday),
          showDate = o.optBoolean("showDate", defaults.showDate),
          showCondition = o.optBoolean("showCondition", defaults.showCondition),
          showWeatherIcon = o.optBoolean("showWeatherIcon", defaults.showWeatherIcon),
          showAqi = o.optBoolean("showAqi", defaults.showAqi),
          showHighLow = o.optBoolean("showHighLow", defaults.showHighLow),
          showCity = o.optBoolean("showCity", defaults.showCity),
          showSolarTrack = o.optBoolean("showSolarTrack", defaults.showSolarTrack),
          showSunTimes = o.optBoolean("showSunTimes", defaults.showSunTimes),
          showDayProgress = o.optBoolean("showDayProgress", defaults.showDayProgress),
          temperatureUnit = TemperatureUnit.fromId(o.optString("temperatureUnit", defaults.temperatureUnit.id)),
          tapAction = WidgetTapAction.fromId(o.optString("tapAction", defaults.tapAction.id)),
          refreshIntervalMinutes = o.optInt("refreshIntervalMinutes", defaults.refreshIntervalMinutes),
          locationMode = LocationMode.fromId(o.optString("locationMode", defaults.locationMode.id)),
          customLat = if (o.has("customLat") && !o.isNull("customLat")) o.optDouble("customLat") else null,
          customLon = if (o.has("customLon") && !o.isNull("customLon")) o.optDouble("customLon") else null,
          customCityName = if (o.has("customCityName") && !o.isNull("customCityName")) o.optString("customCityName") else null,
          customTimeZone = if (o.has("customTimeZone") && !o.isNull("customTimeZone")) o.optString("customTimeZone") else null,
        )
      } catch (_: Exception) {
        WidgetConfig()
      }
    }
  }
}
