package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class CoarseCoordinates(
  val lat: Double,
  val lon: Double,
  val cityName: String?,
  val timezone: String,
)

object DeviceLocationHelper {
  fun hasCoarseLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  suspend fun fetchCoarseLocation(context: Context): CoarseCoordinates? {
    if (!hasCoarseLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

    val providers = buildList {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)
      ) {
        add(LocationManager.FUSED_PROVIDER)
      }
      if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
        add(LocationManager.NETWORK_PROVIDER)
      }
      if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
        add(LocationManager.GPS_PROVIDER)
      }
    }

    var bestLocation: Location? = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
      for (provider in providers) {
        val loc = withTimeoutOrNull(4500L) {
          suspendCancellableCoroutine<Location?> { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
              lm.getCurrentLocation(provider, signal, context.mainExecutor) { result ->
                if (cont.isActive) cont.resume(result)
              }
            } catch (_: Exception) {
              if (cont.isActive) cont.resume(null)
            }
          }
        }
        if (loc != null) {
          bestLocation = loc
          break
        }
      }
    }

    if (bestLocation == null) {
      val allProviders = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
      for (provider in allProviders) {
        val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
        if (bestLocation == null || loc.time > bestLocation.time) {
          bestLocation = loc
        }
      }
    }

    val resolved = bestLocation ?: return null
    val city = reverseGeocode(context, resolved.latitude, resolved.longitude)
    return CoarseCoordinates(
      lat = Math.round(resolved.latitude * 10000.0) / 10000.0,
      lon = Math.round(resolved.longitude * 10000.0) / 10000.0,
      cityName = city,
      timezone = TimeZone.getDefault().id.ifBlank { "auto" },
    )
  }

  private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String? =
    withContext(Dispatchers.IO) {
      if (!Geocoder.isPresent()) return@withContext null
      try {
        val geocoder = Geocoder(context, Locale.getDefault())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          withTimeoutOrNull(2500L) {
            suspendCancellableCoroutine<String?> { cont ->
              geocoder.getFromLocation(lat, lon, 1) { addresses ->
                val addr = addresses.firstOrNull()
                val label = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
                if (cont.isActive) cont.resume(label)
              }
            }
          }
        } else {
          @Suppress("DEPRECATION")
          val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
          addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
        }
      } catch (_: Exception) {
        null
      }
    }
}
