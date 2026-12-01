package com.nexus.attendance.core.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import java.util.Locale

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val label: String
)

/**
 * Foreground-only, one-shot location helper for optional GPS punch verification.
 * Never starts background location services or continuous tracking.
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
    fun captureCurrentLocation(): Result<LocationSnapshot> {
        if (!hasLocationPermission()) {
            return Result.failure(SecurityException("Location permission not granted."))
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return Result.failure(IllegalStateException("Location service unavailable."))

        if (!isLocationEnabled()) {
            return Result.failure(IllegalStateException("Device GPS/Location is turned off."))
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

        return if (bestLocation != null) {
            val label = String.format(
                Locale.US,
                "GPS %.4f, %.4f",
                bestLocation.latitude,
                bestLocation.longitude
            )
            Result.success(
                LocationSnapshot(
                    latitude = bestLocation.latitude,
                    longitude = bestLocation.longitude,
                    label = label
                )
            )
        } else {
            Result.failure(
                IllegalStateException("Unable to acquire a GPS fix right now. Ensure GPS signal is available.")
            )
        }
    }
}
