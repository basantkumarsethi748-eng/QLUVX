package com.example.qluvx.util

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geohash encoding + Haversine distance utility for scalable Nearby Discovery.
 * Stores coarse precision-5 geohashes (~4.9 km cell) so we protect exact privacy
 * while still supporting accurate bounding queries and km distances.
 */
object GeoHashUtil {
    private const val BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz"
    private const val EARTH_RADIUS_KM = 6371.0

    fun encode(latitude: Double, longitude: Double, precision: Int = 5): String {
        var latMin = -90.0
        var latMax = 90.0
        var lonMin = -180.0
        var lonMax = 180.0
        var isEven = true
        var bit = 0
        var ch = 0
        val result = StringBuilder()
        val bits = intArrayOf(16, 8, 4, 2, 1)

        while (result.length < precision) {
            if (isEven) {
                val mid = (lonMin + lonMax) / 2.0
                if (longitude >= mid) {
                    ch = ch or bits[bit]
                    lonMin = mid
                } else {
                    lonMax = mid
                }
            } else {
                val mid = (latMin + latMax) / 2.0
                if (latitude >= mid) {
                    ch = ch or bits[bit]
                    latMin = mid
                } else {
                    latMax = mid
                }
            }
            isEven = !isEven
            if (bit < 4) {
                bit++
            } else {
                result.append(BASE32[ch])
                bit = 0
                ch = 0
            }
        }
        return result.toString()
    }

    /**
     * Rounds raw coordinates to ~1.1 km precision so exact user locations are never written.
     */
    fun coarsenCoord(value: Double): Double {
        return kotlin.math.round(value * 100.0) / 100.0
    }

    /**
     * Returns distance in kilometers using the Haversine formula.
     */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2.0).pow(2.0)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    fun formatDistance(km: Double?): String {
        if (km == null) return "Nearby"
        return when {
            km < 1.0 -> "< 1 km"
            km < 10.0 -> String.format("%.1f km", km)
            else -> String.format("%.0f km", km)
        }
    }

    /**
     * Returns geohash query prefix bounds for scalable Firestore range queries.
     * Precision 4 covers ~39 km × 20 km cell; precision 5 covers ~4.9 km × 4.9 km.
     */
    fun queryPrefixForRadius(geohash: String, radiusKm: Double): String {
        if (geohash.isEmpty()) return ""
        val len = when {
            radiusKm <= 5.0 -> minOf(5, geohash.length)
            radiusKm <= 25.0 -> minOf(4, geohash.length)
            else -> minOf(3, geohash.length)
        }
        return geohash.substring(0, len)
    }
}
