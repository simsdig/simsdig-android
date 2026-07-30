package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.LocationData
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Polygon-only geofence membership (ray casting). The Core attendance API returns zones as
 * polygons only (no circle/radius) and supports several active zones at once (multi-campus
 * schools) — a device counts as "inside" if it falls within ANY returned zone.
 */
object ZoneDetector {

    fun isInsideAnyZone(userLocation: LocationData, zones: List<AttendanceZone>): Boolean {
        return zones.any { isWithinZone(userLocation, it.points) }
    }

    private fun isWithinZone(userLocation: LocationData, polygonPoints: List<GeofencePoint>): Boolean {
        if (polygonPoints.size < 3) return false

        if (isPointInPolygon(userLocation, polygonPoints)) return true

        // A GPS fix's reported accuracy is a radius of uncertainty (up to 50m is accepted as
        // "sufficient" — see LocationData.MAX_ACCURACY_METERS), not a promise of exactness. A fix
        // that lands just outside the polygon can easily mean the true position is inside, or
        // right on the fence line. Without this, users standing genuinely inside the zone get
        // bounced to the outside-zone reason picker purely from ordinary GPS drift.
        return distanceToPolygonMeters(userLocation, polygonPoints) <= userLocation.accuracy
    }

    private fun isPointInPolygon(userLocation: LocationData, polygonPoints: List<GeofencePoint>): Boolean {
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

    /**
     * Shortest distance from the user's fix to the polygon boundary, in meters. Uses a local
     * flat-earth (equirectangular) projection anchored at the user's own latitude — accurate
     * enough at geofence scale (tens to a few hundred meters), far simpler than true geodesic math.
     */
    private fun distanceToPolygonMeters(userLocation: LocationData, polygonPoints: List<GeofencePoint>): Double {
        val metersPerDegreeLat = 111_320.0
        val metersPerDegreeLng = 111_320.0 * cos(Math.toRadians(userLocation.latitude))

        fun toMeters(lat: Double, lng: Double) = (lng * metersPerDegreeLng) to (lat * metersPerDegreeLat)

        val (userX, userY) = toMeters(userLocation.latitude, userLocation.longitude)

        var minDistance = Double.MAX_VALUE
        var j = polygonPoints.size - 1
        for (i in polygonPoints.indices) {
            val (ax, ay) = toMeters(polygonPoints[j].lat, polygonPoints[j].lng)
            val (bx, by) = toMeters(polygonPoints[i].lat, polygonPoints[i].lng)
            minDistance = min(minDistance, distancePointToSegment(userX, userY, ax, ay, bx, by))
            j = i
        }
        return minDistance
    }

    private fun distancePointToSegment(
        px: Double, py: Double,
        ax: Double, ay: Double,
        bx: Double, by: Double
    ): Double {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) {
            0.0
        } else {
            max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / lengthSquared))
        }
        val closestX = ax + t * dx
        val closestY = ay + t * dy
        val distX = px - closestX
        val distY = py - closestY
        return sqrt(distX * distX + distY * distY)
    }
}
