package com.android.feature.attendance.domain.model

data class GeofencePoint(
    val lat: Double,
    val lng: Double
)

/** A geofence polygon returned by /attendance/me/config. Multiple zones support multi-campus schools. */
data class AttendanceZone(
    val id: String,
    val name: String,
    val points: List<GeofencePoint>
)
