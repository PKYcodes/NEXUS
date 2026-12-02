package com.nexus.attendance.core.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.nexus.attendance.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val label: String
)

/**
 * Foreground-only, one-shot location helper for optional GPS punch verification.
 * Resolves coordinates into a human-readable place name (100% free, no API key required)
 * using Android's built-in Geocoder with OpenStreetMap Nominatim fallback, and falls back
 * gracefully to formatted coordinates when offline.
 */
class LocationHelper(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(): Result<LocationSnapshot> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            return@withContext Result.failure(SecurityException("Location permission not granted."))
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext Result.failure(IllegalStateException("Location service unavailable."))

        if (!isLocationEnabled()) {
            return@withContext Result.failure(IllegalStateException("Device GPS/Location is turned off."))
        }

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLocation: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (bestLocation == null || loc.accuracy < bestLocation.accuracy) {
                bestLocation = loc
            }
        }

        if (bestLocation == null) {
            return@withContext Result.failure(
                IllegalStateException("Unable to acquire a GPS fix right now. Ensure GPS signal is available.")
            )
        }

        val lat = bestLocation.latitude
        val lng = bestLocation.longitude
        val resolvedPlace = resolvePlaceName(lat, lng)
            ?: String.format(Locale.US, "GPS %.4f, %.4f", lat, lng)

        Result.success(
            LocationSnapshot(
                latitude = lat,
                longitude = lng,
                label = resolvedPlace
            )
        )
    }

    private suspend fun resolvePlaceName(lat: Double, lng: Double): String? {
        // 1. Try Android's built-in free Geocoder first
        val androidName = resolveWithAndroidGeocoder(lat, lng)
        if (!androidName.isNullOrBlank()) return androidName

        // 2. Fallback to free OpenStreetMap Nominatim (no API key required)
        return resolveWithNominatim(lat, lng)
    }

    private suspend fun resolveWithAndroidGeocoder(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(lat, lng, 1) { addresses ->
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull() }.getOrNull()
        }
        return address?.let { formatAddress(it) }
    }

    private fun formatAddress(address: Address): String? {
        val parts = listOfNotNull(
            address.subLocality?.takeIf { it.isNotBlank() }
                ?: address.thoroughfare?.takeIf { it.isNotBlank() }
                ?: address.featureName?.takeIf { it.isNotBlank() && !it.all(Char::isDigit) },
            address.locality?.takeIf { it.isNotBlank() }
                ?: address.subAdminArea?.takeIf { it.isNotBlank() },
            address.adminArea?.takeIf { it.isNotBlank() }
        ).distinct()
        return parts.take(3).joinToString(", ").takeIf { it.isNotBlank() }
    }

    private fun resolveWithNominatim(lat: Double, lng: Double): String? = runCatching {
        val url = URL(
            String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=16",
                lat,
                lng
            )
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("User-Agent", "NEXUS-Attendance-Android/${BuildConfig.VERSION_NAME}")
            setRequestProperty("Accept", "application/json")
        }
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            return@runCatching null
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val json = JSONObject(body)
        val addr = json.optJSONObject("address")
        if (addr != null) {
            val area = addr.optString("suburb").ifBlank {
                addr.optString("neighbourhood").ifBlank {
                    addr.optString("road").ifBlank { addr.optString("village") }
                }
            }
            val city = addr.optString("city").ifBlank {
                addr.optString("town").ifBlank { addr.optString("state_district") }
            }
            val state = addr.optString("state")
            val formatted = listOf(area, city, state)
                .filter { it.isNotBlank() }
                .distinct()
                .take(3)
                .joinToString(", ")
            if (formatted.isNotBlank()) return@runCatching formatted
        }
        json.optString("display_name")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(3)
            .joinToString(", ")
            .takeIf { it.isNotBlank() }
    }.getOrNull()
}
