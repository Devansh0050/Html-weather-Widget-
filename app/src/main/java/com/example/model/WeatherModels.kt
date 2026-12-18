package com.example.model

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.json.JSONObject
import kotlin.math.roundToInt

data class WeatherData(
  val tempCelsius: Double,
  val highCelsius: Double,
  val lowCelsius: Double,
  val weatherCode: Int,
  val condition: String,
  val sunriseRaw: String,
  val sunsetRaw: String,
  val aqi: Int?,
  val timezone: String,
  val lat: Double,
  val lon: Double,
  val cityName: String?,
  val savedAtMillis: Long,
) {
  val sunriseMinutes: Int
    get() = TimeFormatUtils.parseTimeToMinutes(sunriseRaw) ?: (6 * 60)

  val sunsetMinutes: Int
    get() = TimeFormatUtils.parseTimeToMinutes(sunsetRaw) ?: (18 * 60)

  fun sunriseLabel(use24Hour: Boolean): String =
    TimeFormatUtils.formatMinutesLabel(sunriseMinutes, use24Hour)

  fun sunsetLabel(use24Hour: Boolean): String =
    TimeFormatUtils.formatMinutesLabel(sunsetMinutes, use24Hour)

  fun toJson(): String {
    val o = JSONObject()
    o.put("tempCelsius", tempCelsius)
    o.put("highCelsius", highCelsius)
    o.put("lowCelsius", lowCelsius)
    o.put("weatherCode", weatherCode)
    o.put("condition", condition)
    o.put("sunriseRaw", sunriseRaw)
    o.put("sunsetRaw", sunsetRaw)
    if (aqi != null) o.put("aqi", aqi)
    o.put("timezone", timezone)
    o.put("lat", lat)
    o.put("lon", lon)
    if (cityName != null) o.put("cityName", cityName)
    o.put("savedAtMillis", savedAtMillis)
    return o.toString()
  }

  companion object {
    fun fromJson(raw: String?): WeatherData? {
      if (raw.isNullOrBlank()) return null
      return try {
        val o = JSONObject(raw)
        if (!o.has("tempCelsius")) return null
        WeatherData(
          tempCelsius = o.getDouble("tempCelsius"),
          highCelsius = o.optDouble("highCelsius", o.getDouble("tempCelsius")),
          lowCelsius = o.optDouble("lowCelsius", o.getDouble("tempCelsius")),
          weatherCode = o.optInt("weatherCode", 0),
          condition = o.optString("condition", "Clear"),
          sunriseRaw = o.optString("sunriseRaw", "06:00"),
          sunsetRaw = o.optString("sunsetRaw", "18:00"),
          aqi = if (o.has("aqi") && !o.isNull("aqi")) o.optInt("aqi") else null,
          timezone = o.optString("timezone", "auto"),
          lat = o.optDouble("lat", 0.0),
          lon = o.optDouble("lon", 0.0),
          cityName = if (o.has("cityName") && !o.isNull("cityName")) o.optString("cityName") else null,
          savedAtMillis = o.optLong("savedAtMillis", 0L),
        )
      } catch (_: Exception) {
        null
      }
    }
  }
}

data class ResolvedLocation(
  val lat: Double,
  val lon: Double,
  val timezone: String,
  val cityName: String?,
  val savedAtMillis: Long,
) {
  fun toJson(): String = JSONObject().apply {
    put("lat", lat)
    put("lon", lon)
    put("timezone", timezone)
    if (cityName != null) put("cityName", cityName)
    put("savedAtMillis", savedAtMillis)
  }.toString()

  companion object {
    fun fromJson(raw: String?): ResolvedLocation? {
      if (raw.isNullOrBlank()) return null
      return try {
        val o = JSONObject(raw)
        if (!o.has("lat") || !o.has("lon")) return null
        ResolvedLocation(
          lat = o.getDouble("lat"),
          lon = o.getDouble("lon"),
          timezone = o.optString("timezone", "auto"),
          cityName = if (o.has("cityName") && !o.isNull("cityName")) o.optString("cityName") else null,
          savedAtMillis = o.optLong("savedAtMillis", 0L),
        )
      } catch (_: Exception) {
        null
      }
    }
  }
}

data class CitySearchResult(
  val name: String,
  val admin1: String?,
  val country: String?,
  val latitude: Double,
  val longitude: Double,
  val timezone: String?,
) {
  val subtitle: String
    get() = listOfNotNull(admin1?.takeIf { it.isNotBlank() }, country?.takeIf { it.isNotBlank() })
      .joinToString(", ")

  val displayLabel: String
    get() = if (country.isNullOrBlank()) name else "$name, $country"
}

enum class WeatherIconKind {
  SUN,
  MOON,
  CLOUD,
  PARTLY_DAY,
  PARTLY_NIGHT,
  RAIN,
  STORM,
  SNOW,
  FOG,
  WIND,
}

object WmoWeatherMapper {
  fun codeToCondition(code: Int): String = when (code) {
    0 -> "Clear"
    1 -> "Mostly Clear"
    2 -> "Partly Cloudy"
    3 -> "Cloudy"
    45, 48 -> "Fog"
    51 -> "Light Drizzle"
    53 -> "Drizzle"
    55 -> "Heavy Drizzle"
    56, 57 -> "Freezing Drizzle"
    61 -> "Light Rain"
    63 -> "Rain"
    65 -> "Heavy Rain"
    66, 67 -> "Freezing Rain"
    71 -> "Light Snow"
    73 -> "Snow"
    75 -> "Heavy Snow"
    77 -> "Snow Grains"
    80, 81 -> "Rain Showers"
    82 -> "Heavy Showers"
    85, 86 -> "Snow Showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Clear"
  }

  fun resolveIconKind(condition: String, isNight: Boolean): WeatherIconKind {
    val text = condition.lowercase(Locale.US)
    return when {
      Regex("thunder|storm|lightning|t-storm").containsMatchIn(text) -> WeatherIconKind.STORM
      Regex("snow|blizzard|flurr|sleet|hail|ice|wintry").containsMatchIn(text) -> WeatherIconKind.SNOW
      Regex("drizzle|sprinkle|shower|rain|downpour").containsMatchIn(text) -> WeatherIconKind.RAIN
      Regex("fog|mist|haze|smoke|dust|sand").containsMatchIn(text) -> WeatherIconKind.FOG
      Regex("wind|breez|gale").containsMatchIn(text) -> WeatherIconKind.WIND
      Regex("partly|mostly clear|few clouds|scattered").containsMatchIn(text) ->
        if (isNight) WeatherIconKind.PARTLY_NIGHT else WeatherIconKind.PARTLY_DAY
      Regex("cloud|overcast|gloom").containsMatchIn(text) -> WeatherIconKind.CLOUD
      else -> if (isNight) WeatherIconKind.MOON else WeatherIconKind.SUN
    }
  }
}

object AqiCalculator {
  private val breakpoints = arrayOf(
    doubleArrayOf(0.0, 12.0, 0.0, 50.0),
    doubleArrayOf(12.1, 35.4, 51.0, 100.0),
    doubleArrayOf(35.5, 55.4, 101.0, 150.0),
    doubleArrayOf(55.5, 150.4, 151.0, 200.0),
    doubleArrayOf(150.5, 250.4, 201.0, 300.0),
    doubleArrayOf(250.5, 500.4, 301.0, 500.0),
  )

  fun pm25ToUsAqi(pm25: Double): Int? {
    if (!pm25.isFinite() || pm25 < 0.0) return null
    for (row in breakpoints) {
      if (pm25 <= row[1]) {
        val value = ((row[3] - row[2]) / (row[1] - row[0])) * (pm25 - row[0]) + row[2]
        return value.roundToInt().coerceIn(0, 500)
      }
    }
    return 500
  }
}

data class ZonedClockParts(
  val hour24: Int,
  val minute: Int,
  val second: Int,
  val dayOfWeek: Int,
  val dayOfMonth: Int,
  val monthIndex: Int,
) {
  val hourDisplay: (Boolean) -> String = { use24Hour ->
    if (use24Hour) String.format(Locale.US, "%02d", hour24)
    else (hour24 % 12).let { if (it == 0) 12 else it }.toString()
  }

  val minuteDisplay: String
    get() = String.format(Locale.US, "%02d", minute)

  val period: String
    get() = if (hour24 >= 12) "PM" else "AM"

  val weekdayUpper: String
    get() = WEEKDAYS.getOrElse(dayOfWeek - 1) { "MONDAY" }

  val shortDateUpper: String
    get() = "${MONTHS.getOrElse(monthIndex) { "JAN" }} $dayOfMonth"

  val dayProgressPercent: Float
    get() = (((hour24 * 3600 + minute * 60 + second) / 86400.0) * 100.0)
      .toFloat()
      .coerceIn(0f, 100f)

  val minutesOfDay: Float
    get() = hour24 * 60f + minute + second / 60f

  companion object {
    private val WEEKDAYS = listOf(
      "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"
    )
    private val MONTHS = listOf(
      "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    )
  }
}

object TimeFormatUtils {
  private val ISO_TIME = Regex("T(\\d{1,2}):(\\d{2})")
  private val CLOCK_TIME = Regex("^(\\d{1,2}):(\\d{2})(?:\\s*(AM|PM))?$", RegexOption.IGNORE_CASE)

  fun zonedParts(nowMillis: Long, tzId: String?): ZonedClockParts {
    val tz = if (!tzId.isNullOrBlank() && tzId != "auto") {
      val resolved = TimeZone.getTimeZone(tzId)
      if (resolved.id == "GMT" && !tzId.equals("GMT", true) && !tzId.equals("UTC", true)) {
        TimeZone.getDefault()
      } else {
        resolved
      }
    } else {
      TimeZone.getDefault()
    }
    val cal = Calendar.getInstance(tz)
    cal.timeInMillis = nowMillis
    return ZonedClockParts(
      hour24 = cal.get(Calendar.HOUR_OF_DAY),
      minute = cal.get(Calendar.MINUTE),
      second = cal.get(Calendar.SECOND),
      dayOfWeek = cal.get(Calendar.DAY_OF_WEEK),
      dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
      monthIndex = cal.get(Calendar.MONTH),
    )
  }

  fun parseTimeToMinutes(value: String?): Int? {
    if (value.isNullOrBlank()) return null
    val str = value.trim()
    ISO_TIME.find(str)?.let { m ->
      val h = m.groupValues[1].toIntOrNull() ?: return null
      val min = m.groupValues[2].toIntOrNull() ?: return null
      return h * 60 + min
    }
    CLOCK_TIME.matchEntire(str)?.let { m ->
      var h = m.groupValues[1].toIntOrNull() ?: return null
      val min = m.groupValues[2].toIntOrNull() ?: return null
      val period = m.groupValues[3].uppercase(Locale.US)
      if (period == "PM" && h < 12) h += 12
      if (period == "AM" && h == 12) h = 0
      return h * 60 + min
    }
    return null
  }

  fun formatMinutesLabel(totalMinutes: Int, use24Hour: Boolean): String {
    val clamped = ((totalMinutes % 1440) + 1440) % 1440
    val h24 = clamped / 60
    val m = clamped % 60
    return if (use24Hour) {
      String.format(Locale.US, "%02d:%02d", h24, m)
    } else {
      val h12 = if (h24 % 12 == 0) 12 else h24 % 12
      val period = if (h24 >= 12) "PM" else "AM"
      String.format(Locale.US, "%d:%02d %s", h12, m, period)
    }
  }

  fun isNight(parts: ZonedClockParts, sunriseMinutes: Int, sunsetMinutes: Int): Boolean {
    val nowMin = parts.minutesOfDay
    return nowMin < sunriseMinutes || nowMin >= sunsetMinutes
  }
}
