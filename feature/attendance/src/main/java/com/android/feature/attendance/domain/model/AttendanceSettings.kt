package com.android.feature.attendance.domain.model

/**
 * Schedule information for a specific day
 */
data class DaySchedule(
    val day: Int, // 1-7 (Monday-Sunday)
    val isActive: Boolean,
    val schoolStart: String? = null,   // HH:mm format
    val schoolEnd: String? = null,     // HH:mm format
    val checkInStart: String?, // HH:mm format, e.g., "07:00"
    val checkInEnd: String? = null,   // HH:mm format
    val checkOutStart: String? = null, // HH:mm format
    val checkOutEnd: String? = null,   // HH:mm format
    val checkOutTime: String? = null   // Legacy HH:mm format
)

/**
 * Geofence point for polygon type
 */
data class GeofencePoint(
    val lat: Double,
    val lng: Double
)

/**
 * Extended school settings with attendance-specific configuration
 */
data class AttendanceSettings(
    val schoolName: String,
    val timezone: String,
    val geofence: Geofence,
    val lateToleranceMinutes: Int,
    val absentToleranceMinutes: Int,
    val checkOutEnd: String?, // Default end time for check-out window, e.g., "15:00"
    val schedule: List<DaySchedule>
)

/**
 * Geofence configuration (supports both circle and polygon types)
 */
data class Geofence(
    val type: String = "circle",
    // Circle type fields
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val radius: Double = 0.0, // meters
    // Polygon type fields
    val points: List<GeofencePoint> = emptyList()
)
