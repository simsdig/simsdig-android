package com.android.feature.attendance.domain.model

/** The caller's verdict for one obligation on one date — returned by check-in/out and /me/history. */
data class AttendanceRecord(
    val id: String,
    /** A plain calendar day, `yyyy-MM-dd` — never an instant, so it carries no timezone. */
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
    val note: String?,
    /**
     * This check-in found the day already established, so nothing was written (CR-612).
     *
     * The request still succeeded — a second arrival is a fact to confirm, not an error to report —
     * and the record alongside it is the day as it already stood. Always false on a history row.
     */
    val alreadyPresent: Boolean = false
)
