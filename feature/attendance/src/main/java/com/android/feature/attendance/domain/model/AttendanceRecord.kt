package com.android.feature.attendance.domain.model

/** The caller's verdict for one day — returned by check-in/out, /me/history and /me/submissions. */
data class AttendanceRecord(
    val id: String,
    /** A plain calendar day, `yyyy-MM-dd` — never an instant, so it carries no timezone. */
    val date: String,
    val slotId: String,
    val outcome: AttendanceOutcome,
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
    val alreadyPresent: Boolean = false,
    /** Who set [outcome]. A [StatusSource.SELF] day on a date not yet passed is the one the reader may cancel. */
    val statusSource: StatusSource = StatusSource.TAP,
    /** The approved letter behind a [StatusSource.LETTER] status, copied at approval. */
    val letterNumber: String? = null,
    /** The permanent key of the photo a self-submitted status carries. */
    val evidenceKey: String? = null,
    val groupId: String = slotId,
    /** Null while no tap has picked one on a day with several schedules. */
    val scheduleId: String? = null
)
