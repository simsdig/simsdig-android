package com.android.feature.attendance.domain.model

data class GeofencePoint(
    val lat: Double,
    val lng: Double
)

data class AttendanceZone(
    val id: String,
    val name: String,
    val points: List<GeofencePoint>
)
