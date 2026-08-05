package com.android.feature.attendance.domain.model

/** Own outcome totals across a date range, from GET /attendance/me/recap. */
data class AttendanceRecap(
    val from: String,
    val to: String,
    val pending: Int = 0,
    val present: Int = 0,
    /** Days an accepted reason settled — Izin and Sakit alike. See [AttendanceOutcome.PERMIT]. */
    val permit: Int = 0,
    val absent: Int = 0,
    val late: Int = 0,
    val total: Int = 0
)
