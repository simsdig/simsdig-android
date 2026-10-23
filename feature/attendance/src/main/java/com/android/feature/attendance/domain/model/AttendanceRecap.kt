package com.android.feature.attendance.domain.model

data class AttendanceRecap(
    val from: String,
    val to: String,
    val counts: Map<AttendanceOutcome, Int> = emptyMap(),
    val late: Int = 0,
    val total: Int = 0
) {
    fun count(outcome: AttendanceOutcome): Int = counts[outcome] ?: 0
}
