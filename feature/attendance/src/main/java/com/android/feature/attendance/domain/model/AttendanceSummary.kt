package com.android.feature.attendance.domain.model

data class AttendanceSummary(
    val present: Int = 0,
    val late: Int = 0,
    val permit: Int = 0,
    val sick: Int = 0,
    val absent: Int = 0,
    val businessTrip: Int = 0,
    val total: Int = 0
)
