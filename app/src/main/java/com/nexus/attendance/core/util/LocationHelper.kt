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
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.nexus.attendance.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
 * Acquires a fresh location fix and resolves coordinates into a real place name (100% free,
 * zero API key required) using a 3-tier pipeline with strict timeouts:
 * 1. Android native Geocoder (API 33+ GeocodeListener handling both onGeocode & onError)
 * 2. BigDataCloud Free Reverse-Geocode API (fast, no key, reliable in India)
 * 3. OpenStreetMap Nominatim fallback
 * 4. Formatted GPS coordinates if completely offline.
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

        val bestLocation = acquireBestLocation(lm)
            ?: return@withContext Result.failure(
                IllegalStateException("Unable to acquire a GPS fix right now. Ensure GPS signal is available.")
            )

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

    @SuppressLint("MissingPermission")
    private suspend fun acquireBestLocation(lm: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLast: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (bestLast == null || loc.time > bestLast.time) {
                bestLast = loc
            }
        }

        // If we have a recent fix (< 3 minutes old), use it right away for speed
        if (bestLast != null && (System.currentTimeMillis() - bestLast.time) < 180_000L) {
            return bestLast
        }

        // Otherwise request a fresh one-shot fix on Android 11+ (with 4s timeout)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val freshProvider = when {
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> null
            }
            if (freshProvider != null) {
                val fresh = withTimeoutOrNull(4_000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            lm.getCurrentLocation(
                                freshProvider,
                                signal,
                                context.mainExecutor
                            ) { location ->
                                if (cont.isActive) cont.resume(location)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }

        return bestLast
    }

    private suspend fun resolvePlaceName(lat: Double, lng: Double): String? {
        // Tier 1: Android built-in Geocoder (3.5s timeout, properly handles onError)
        val androidName = withTimeoutOrNull(3_500L) {
            resolveWithAndroidGeocoder(lat, lng)
        }
        if (!androidName.isNullOrBlank()) return androidName

        // Tier 2: BigDataCloud Free Reverse Geocode API (fast, no API key, reliable on mobile)
        val bdcName = withTimeoutOrNull(4_500L) {
            resolveWithBigDataCloud(lat, lng)
        }
        if (!bdcName.isNullOrBlank()) return bdcName

        // Tier 3: OpenStreetMap Nominatim backup
        return withTimeoutOrNull(4_500L) {
            resolveWithNominatim(lat, lng)
        }
    }

    private suspend fun resolveWithAndroidGeocoder(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(
                        lat,
                        lng,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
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

    private fun resolveWithBigDataCloud(lat: Double, lng: Double): String? = runCatching {
        val url = URL(
            String.format(
                Locale.US,
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.6f&longitude=%.6f&localityLanguage=en",
                lat,
                lng
            )
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4_000
            readTimeout = 4_000
            setRequestProperty("Accept", "application/json")
        }
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            return@runCatching null
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val json = JSONObject(body)
        val locality = json.optString("locality").trim()
        val city = json.optString("city").trim()
        val state = json.optString("principalSubdivision").trim()
        listOf(locality, city, state)
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)
            .joinToString(", ")
            .takeIf { it.isNotBlank() }
    }.getOrNull()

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
            connectTimeout = 4_000
            readTimeout = 4_000
            setRequestProperty("User-Agent", "NEXUS-Attendance-Android/${BuildConfig.VERSION_NAME} (pkycodes@gmail.com)")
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
