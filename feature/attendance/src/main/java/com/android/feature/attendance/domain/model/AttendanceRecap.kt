package com.android.feature.attendance.domain.model

/** Own day counts per status across a date range, from GET /attendance/me/recap. */
data class AttendanceRecap(
    val from: String,
    val to: String,
    /** One count per status, zero for a status with no day in the range. */
    val counts: Map<AttendanceOutcome, Int> = emptyMap(),
    /** Days flagged late. */
    val late: Int = 0,
    val total: Int = 0
) {
    fun count(outcome: AttendanceOutcome): Int = counts[outcome] ?: 0
}
