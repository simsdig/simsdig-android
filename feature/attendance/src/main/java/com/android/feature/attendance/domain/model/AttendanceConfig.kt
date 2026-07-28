package com.android.feature.attendance.domain.model

/** Bootstrap payload from GET /attendance/me/config — everything the day-attendance screen renders. */
data class AttendanceConfig(
    val serverTime: String,
    val timeZone: String,
    val zones: List<AttendanceZone>,
    val slots: List<AttendanceSlot>,
    val reasons: List<AttendanceReason>
)
