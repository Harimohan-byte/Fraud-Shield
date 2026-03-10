package com.fraudshield.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class CityInfo(
    val city: String?,
    val state: String?,
    val latitude: Double,
    val longitude: Double
)

object LocationHelper {

    private const val TAG = "LocationHelper"

    /**
     * Gets approximate city-level location (coarse location only).
     * Returns null if permission not granted or location unavailable.
     *
     * This is privacy-first: only city name, no precise GPS coordinates.
     */
    suspend fun getCityFromDevice(context: Context): CityInfo? = withContext(Dispatchers.IO) {
        try {
            // Check permission
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "Location permission not granted")
                return@withContext null
            }

            // Use device's last known location (cached, no GPS drain)
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE)
                    as android.location.LocationManager

            val location = locationManager.getLastKnownLocation(
                android.location.LocationManager.NETWORK_PROVIDER
            ) ?: locationManager.getLastKnownLocation(
                android.location.LocationManager.PASSIVE_PROVIDER
            )

            if (location == null) {
                Log.w(TAG, "No cached location available")
                return@withContext null
            }

            // Reverse geocode to city name
            val geocoder = Geocoder(context, Locale.getDefault())

            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                geocoder.getFromLocation(location.latitude, location.longitude, 1)
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(location.latitude, location.longitude, 1)
            }

            val address = addresses?.firstOrNull()

            CityInfo(
                city = address?.locality ?: address?.subAdminArea ?: "Unknown",
                state = address?.adminArea ?: address?.countryName ?: "Unknown",
                latitude = location.latitude,
                longitude = location.longitude
            )

        } catch (e: Exception) {
            Log.e(TAG, "Error getting location", e)
            null
        }
    }
}


