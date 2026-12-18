package com.example.data

import android.content.Context
import com.example.model.AqiCalculator
import com.example.model.CitySearchResult
import com.example.model.LocationMode
import com.example.model.ResolvedLocation
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.model.WmoWeatherMapper
import java.net.URLEncoder
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

sealed interface WeatherFetchResult {
  data class Success(val data: WeatherData, val fromCache: Boolean) : WeatherFetchResult
  data class Failure(val cached: WeatherData?, val message: String) : WeatherFetchResult
}

class WeatherRepository(
  private val prefs: WidgetPreferencesRepository,
) {
  companion object {
    private const val LOCATION_TTL_MS = 24L * 60L * 60L * 1000L
    private const val SOFT_WEATHER_TTL_MS = 2L * 60L * 1000L
    private const val FALLBACK_LAT = 20.5937
    private const val FALLBACK_LON = 78.9629
    private const val FALLBACK_TZ = "Asia/Kolkata"

    private val IP_GEO_ENDPOINTS = listOf(
      "https://get.geojs.io/v1/ip/geo.json",
      "https://ipwho.is/",
      "https://ipapi.co/json/",
      "https://freeipapi.com/api/json",
      "https://ipinfo.io/json",
    )

    private val sharedClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    }

    fun create(context: Context): WeatherRepository =
      WeatherRepository(WidgetPreferencesRepository(context.applicationContext))
  }

  suspend fun fetchWeather(
    config: WidgetConfig,
    forceRefresh: Boolean = false,
  ): WeatherFetchResult = withContext(Dispatchers.IO) {
    val cached = prefs.getCachedWeather()
    val location = resolveLocation(config)
    val now = System.currentTimeMillis()

    val sameCoords = cached != null &&
      kotlin.math.abs(cached.lat - location.lat) < 0.02 &&
      kotlin.math.abs(cached.lon - location.lon) < 0.02
    val ttlMs = if (config.refreshIntervalMinutes <= 5) {
      SOFT_WEATHER_TTL_MS
    } else {
      minOf(config.refreshIntervalMinutes * 60_000L / 2L, 15L * 60_000L)
    }

    if (!forceRefresh && cached != null && sameCoords && (now - cached.savedAtMillis) < ttlMs) {
      return@withContext WeatherFetchResult.Success(cached, fromCache = true)
    }

    val tzParam = URLEncoder.encode(
      location.timezone.takeIf { it.isNotBlank() && it != "auto" } ?: "auto",
      "UTF-8"
    )
    val latStr = String.format(Locale.US, "%.4f", location.lat)
    val lonStr = String.format(Locale.US, "%.4f", location.lon)

    val forecastUrl =
      "https://api.open-meteo.com/v1/forecast?latitude=$latStr&longitude=$lonStr" +
        "&current=temperature_2m,weather_code" +
        "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset" +
        "&timezone=$tzParam&forecast_days=1"

    val aqiUrl =
      "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$latStr&longitude=$lonStr" +
        "&current=us_aqi,pm2_5&timezone=$tzParam"

    val (forecastJson, aqiJson) = coroutineScope {
      val fDeferred = async { getJson(forecastUrl) }
      val aDeferred = async { getJson(aqiUrl) }
      fDeferred.await() to aDeferred.await()
    }

    if (forecastJson == null) {
      return@withContext WeatherFetchResult.Failure(
        cached = cached,
        message = "Network unavailable"
      )
    }

    val current = forecastJson.optJSONObject("current")
    val daily = forecastJson.optJSONObject("daily")
    if (current == null || daily == null) {
      return@withContext WeatherFetchResult.Failure(
        cached = cached,
        message = "Malformed weather response"
      )
    }

    val temp = current.optDouble("temperature_2m", Double.NaN)
    if (!temp.isFinite()) {
      return@withContext WeatherFetchResult.Failure(
        cached = cached,
        message = "Missing temperature"
      )
    }

    val code = current.optInt("weather_code", 0)
    val maxArr = daily.optJSONArray("temperature_2m_max")
    val minArr = daily.optJSONArray("temperature_2m_min")
    val srArr = daily.optJSONArray("sunrise")
    val ssArr = daily.optJSONArray("sunset")

    val high = maxArr?.optDouble(0, temp)?.takeIf { it.isFinite() } ?: temp
    val low = minArr?.optDouble(0, temp)?.takeIf { it.isFinite() } ?: temp
    val sunrise = srArr?.optString(0)?.takeIf { it.isNotBlank() } ?: "06:00"
    val sunset = ssArr?.optString(0)?.takeIf { it.isNotBlank() } ?: "18:00"
    val resolvedTz = forecastJson.optString("timezone")
      .takeIf { it.isNotBlank() && it != "auto" }
      ?: location.timezone.takeIf { it.isNotBlank() && it != "auto" }
      ?: TimeZone.getDefault().id

    var aqi: Int? = if (sameCoords) cached.aqi else null
    val aqiCurrent = aqiJson?.optJSONObject("current")
    if (aqiCurrent != null) {
      val rawUsAqi = if (aqiCurrent.has("us_aqi") && !aqiCurrent.isNull("us_aqi")) {
        aqiCurrent.optDouble("us_aqi", Double.NaN)
      } else Double.NaN
      val rawPm25 = if (aqiCurrent.has("pm2_5") && !aqiCurrent.isNull("pm2_5")) {
        aqiCurrent.optDouble("pm2_5", Double.NaN)
      } else Double.NaN
      when {
        rawUsAqi.isFinite() && rawUsAqi >= 0.0 -> aqi = Math.round(rawUsAqi).toInt()
        rawPm25.isFinite() && rawPm25 >= 0.0 -> aqi = AqiCalculator.pm25ToUsAqi(rawPm25) ?: aqi
      }
    }

    val weather = WeatherData(
      tempCelsius = temp,
      highCelsius = high,
      lowCelsius = low,
      weatherCode = code,
      condition = WmoWeatherMapper.codeToCondition(code),
      sunriseRaw = sunrise,
      sunsetRaw = sunset,
      aqi = aqi,
      timezone = resolvedTz,
      lat = location.lat,
      lon = location.lon,
      cityName = location.cityName ?: if (sameCoords) cached.cityName else null,
      savedAtMillis = now,
    )

    prefs.saveWeather(weather)
    if (config.locationMode == LocationMode.AUTO_IP && resolvedTz != location.timezone) {
      prefs.saveLocation(location.copy(timezone = resolvedTz, savedAtMillis = now))
    }

    WeatherFetchResult.Success(weather, fromCache = false)
  }

  private suspend fun resolveLocation(config: WidgetConfig): ResolvedLocation {
    if ((config.locationMode == LocationMode.CUSTOM || config.locationMode == LocationMode.GPS) &&
      config.customLat != null && config.customLon != null &&
      config.customLat.isFinite() && config.customLon.isFinite()
    ) {
      return ResolvedLocation(
        lat = config.customLat,
        lon = config.customLon,
        timezone = config.customTimeZone ?: "auto",
        cityName = config.customCityName,
        savedAtMillis = System.currentTimeMillis(),
      )
    }

    val cachedLoc = prefs.getCachedLocation()
    val now = System.currentTimeMillis()
    if (cachedLoc != null && (now - cachedLoc.savedAtMillis) < LOCATION_TTL_MS) {
      return cachedLoc
    }

    val fresh = detectLocationByIp()
    if (fresh != null) {
      prefs.saveLocation(fresh)
      return fresh
    }

    return cachedLoc ?: ResolvedLocation(
      lat = FALLBACK_LAT,
      lon = FALLBACK_LON,
      timezone = TimeZone.getDefault().id.ifBlank { FALLBACK_TZ },
      cityName = null,
      savedAtMillis = now,
    )
  }

  suspend fun detectLocationByIp(): ResolvedLocation? = withContext(Dispatchers.IO) {
    for (url in IP_GEO_ENDPOINTS) {
      val json = getJson(url) ?: continue
      val parsed = parseIpGeo(json)
      if (parsed != null) return@withContext parsed
    }
    null
  }

  private fun parseIpGeo(data: JSONObject): ResolvedLocation? {
    var lat = data.optDouble("latitude", Double.NaN)
    if (!lat.isFinite()) lat = data.optDouble("lat", Double.NaN)
    var lon = data.optDouble("longitude", Double.NaN)
    if (!lon.isFinite()) lon = data.optDouble("lon", Double.NaN)
    if (!lon.isFinite()) lon = data.optDouble("lng", Double.NaN)

    if ((!lat.isFinite() || !lon.isFinite()) && data.has("loc")) {
      val parts = data.optString("loc").split(",")
      if (parts.size == 2) {
        val la = parts[0].trim().toDoubleOrNull()
        val lo = parts[1].trim().toDoubleOrNull()
        if (la != null && lo != null) {
          lat = la
          lon = lo
        }
      }
    }
    if (!lat.isFinite() || !lon.isFinite() || (lat == 0.0 && lon == 0.0)) return null

    var tz: String? = null
    val tzObj = data.optJSONObject("timezone")
    if (tzObj != null) {
      tz = tzObj.optString("id").takeIf { it.isNotBlank() }
    } else {
      tz = data.optString("timezone").takeIf { it.isNotBlank() }
    }
    if (tz == null) tz = data.optString("time_zone").takeIf { it.isNotBlank() }
    if (tz == null) tz = data.optString("timeZone").takeIf { it.isNotBlank() }

    val city = data.optString("city").takeIf { it.isNotBlank() }
      ?: data.optString("cityName").takeIf { it.isNotBlank() }

    return ResolvedLocation(
      lat = Math.round(lat * 10000.0) / 10000.0,
      lon = Math.round(lon * 10000.0) / 10000.0,
      timezone = tz ?: "auto",
      cityName = city,
      savedAtMillis = System.currentTimeMillis(),
    )
  }

  suspend fun searchCities(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
    val trimmed = query.trim()
    if (trimmed.length < 2) return@withContext emptyList()
    val encoded = URLEncoder.encode(trimmed, "UTF-8")
    val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
    val json = getJson(url) ?: return@withContext emptyList()
    val arr = json.optJSONArray("results") ?: return@withContext emptyList()
    buildList {
      for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val name = item.optString("name").takeIf { it.isNotBlank() } ?: continue
        val lat = item.optDouble("latitude", Double.NaN)
        val lon = item.optDouble("longitude", Double.NaN)
        if (!lat.isFinite() || !lon.isFinite()) continue
        add(
          CitySearchResult(
            name = name,
            admin1 = item.optString("admin1").takeIf { it.isNotBlank() },
            country = item.optString("country").takeIf { it.isNotBlank() },
            latitude = Math.round(lat * 10000.0) / 10000.0,
            longitude = Math.round(lon * 10000.0) / 10000.0,
            timezone = item.optString("timezone").takeIf { it.isNotBlank() },
          )
        )
      }
    }
  }

  private fun getJson(url: String): JSONObject? {
    return try {
      val req = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .header("User-Agent", "SolsticeWeatherWidget/1.0 (Android)")
        .build()
      sharedClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return null
        val body = resp.body?.string() ?: return null
        JSONObject(body)
      }
    } catch (_: Exception) {
      null
    }
  }
}
