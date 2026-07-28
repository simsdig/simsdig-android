package com.android.feature.attendance.domain.model

/** Own recap from GET /attendance/summary. */
data class AttendanceSummary(
    val present: Int = 0,
    val permit: Int = 0,
    val sick: Int = 0,
    val onDuty: Int = 0,
    val alpha: Int = 0,
    val total: Int = 0
)
