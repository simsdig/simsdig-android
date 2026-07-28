package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.LocationData

/**
 * Polygon-only geofence membership (ray casting). The Core attendance API returns zones as
 * polygons only (no circle/radius) and supports several active zones at once (multi-campus
 * schools) — a device counts as "inside" if it falls within ANY returned zone.
 */
object ZoneDetector {

    fun isInsideAnyZone(userLocation: LocationData, zones: List<AttendanceZone>): Boolean {
        return zones.any { isPointInPolygon(userLocation, it.points) }
    }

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
}
