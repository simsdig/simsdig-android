package com.android.feature.attendance.domain.model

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
    val alreadyPresent: Boolean = false,
    val statusSource: StatusSource = StatusSource.TAP,
    val letterNumber: String? = null,
    val evidenceKey: String? = null,
    val groupId: String = slotId,
    val scheduleId: String? = null
) {
    val isEvidencePdf: Boolean
        get() = evidenceKey?.substringBefore('?')?.endsWith(".pdf", ignoreCase = true) == true

    fun isCancellable(today: String): Boolean = statusSource == StatusSource.SELF && date >= today
}
