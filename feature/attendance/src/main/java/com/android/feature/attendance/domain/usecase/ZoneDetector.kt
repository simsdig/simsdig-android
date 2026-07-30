package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint

object ZoneDetector {

    fun isGeofenceEnforced(slot: AttendanceSlot?, zones: List<AttendanceZone>): Boolean =
        slot?.requiresGeofence == true && zones.isNotEmpty()

    fun isInsideAnyZone(latitude: Double, longitude: Double, zones: List<AttendanceZone>): Boolean =
        zones.any { isPointInPolygon(latitude, longitude, it.points) }

    private fun isPointInPolygon(
        latitude: Double,
        longitude: Double,
        polygonPoints: List<GeofencePoint>
    ): Boolean {
        if (polygonPoints.size < 3) return false

        var isInside = false
        var j = polygonPoints.size - 1

        for (i in polygonPoints.indices) {
            val xi = polygonPoints[i].lng
            val yi = polygonPoints[i].lat
            val xj = polygonPoints[j].lng
            val yj = polygonPoints[j].lat

            val intersect = ((yi > latitude) != (yj > latitude)) &&
                    (longitude < (xj - xi) * (latitude - yi) / (yj - yi) + xi)

            if (intersect) isInside = !isInside
            j = i
        }

        return isInside
    }
}
