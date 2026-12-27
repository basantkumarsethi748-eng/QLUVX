package com.example.qluvx.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

data class CoarseLocation(
    val latitude: Double,
    val longitude: Double,
    val geohash: String
)

object LocationHelper {

    fun hasCoarseLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCoarseLocation(context: Context): CoarseLocation? {
        if (!hasCoarseLocationPermission(context)) return null
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val loc = client.lastLocation.await()
                ?: client.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    CancellationTokenSource().token
                ).await()
                ?: return null
            val lat = GeoHashUtil.coarsenCoord(loc.latitude)
            val lon = GeoHashUtil.coarsenCoord(loc.longitude)
            CoarseLocation(
                latitude = lat,
                longitude = lon,
                geohash = GeoHashUtil.encode(lat, lon, precision = 5)
            )
        } catch (_: Exception) {
            null
        }
    }
}
