package com.android.feature.attendance.domain.model

/** The caller's verdict for one obligation on one date — returned by check-in/out and /me/history. */
data class AttendanceRecord(
    val id: String,
    val date: String,
    val slotId: String,
    val outcome: AttendanceOutcome,
    val reasonId: String?,
    val checkInAt: String?,
    val checkOutAt: String?,
    val isLate: Boolean,
    val lateMinutes: Int,
    val isEarlyLeave: Boolean,
    val earlyLeaveMinutes: Int,
    val missingCheckIn: Boolean,
    val missingCheckOut: Boolean,
    val workMinutes: Int?,
    val note: String?
)
