package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.LocationData
import com.android.feature.attendance.domain.model.GeofencePoint
import kotlin.math.*

/**
 * Zone detector for geofence-based attendance.
 * Supports both circle (Haversine formula) and polygon (Point-in-Polygon algorithm).
 *
 * Pure domain logic, no Android dependencies.
 */
object ZoneDetector {

    data class SchoolZone(
        val centerLat: Double,
        val centerLng: Double,
        val radiusMeters: Double,
        val type: String = "circle",
        val polygonPoints: List<GeofencePoint> = emptyList()
    )

    private const val EARTH_RADIUS_METERS = 6371000.0

    fun isUserInsideZone(userLocation: LocationData, schoolZone: SchoolZone): Boolean {
        return when (schoolZone.type.lowercase()) {
            "polygon" -> isPointInPolygon(userLocation, schoolZone.polygonPoints)
            else -> {
                // Default to circle detection
                val distanceMeters = calculateDistance(userLocation, schoolZone)
                distanceMeters <= schoolZone.radiusMeters
            }
        }
    }

    /**
     * Ray casting algorithm for point-in-polygon detection
     */
    private fun isPointInPolygon(userLocation: LocationData, polygonPoints: List<GeofencePoint>): Boolean {
        if (polygonPoints.size < 3) return false

        val userLat = userLocation.latitude
        val userLng = userLocation.longitude

        var isInside = false
        var j = polygonPoints.size - 1

        for (i in polygonPoints.indices) {
            val xi = polygonPoints[i].lng
            val yi = polygonPoints[i].lat
            val xj = polygonPoints[j].lng
            val yj = polygonPoints[j].lat

            val intersect = ((yi > userLat) != (yj > userLat)) &&
                    (userLng < (xj - xi) * (userLat - yi) / (yj - yi) + xi)

            if (intersect) isInside = !isInside
            j = i
        }

        return isInside
    }

    fun calculateDistance(userLocation: LocationData, schoolZone: SchoolZone): Double {
        return haversineDistance(
            lat1 = userLocation.latitude,
            lng1 = userLocation.longitude,
            lat2 = schoolZone.centerLat,
            lng2 = schoolZone.centerLng
        )
    }

    fun calculateDistance(location1: LocationData, location2: LocationData): Double {
        return haversineDistance(
            lat1 = location1.latitude,
            lng1 = location1.longitude,
            lat2 = location2.latitude,
            lng2 = location2.longitude
        )
    }

    private fun haversineDistance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = (lat2 - lat1).toRadians()
        val dLng = (lng2 - lng1).toRadians()

        val lat1Rad = lat1.toRadians()
        val lat2Rad = lat2.toRadians()

        val a = sin(dLat / 2).pow(2) + cos(lat1Rad) * cos(lat2Rad) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return EARTH_RADIUS_METERS * c
    }

    private fun Double.toRadians() = this * PI / 180.0
}
