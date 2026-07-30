package com.android.feature.attendance.data.local

/**
 * What the reader actually sent with one punch, kept on the device so the screen can show it back.
 *
 * The punch endpoints accept `photoKey` and `note`, but **no self-service attendance payload returns
 * the photo**: `attendance-me-record` (the punch response and `/me/history`) carries `note` and
 * `reasonId` and nothing else about the evidence, and `attendance-me-slot` (`/me/config`) carries
 * neither. So the note has a server-side source and the photo has none — this store is the only
 * thing that can answer "show me the photo I just sent".
 *
 * Device-local by construction: a reinstall, a cleared app or a second phone has no entries, and the
 * card falls back to the record's own note rather than claiming there was no evidence. A server
 * field on the record (a `photoUrl`, the way letters carry their attachments) is what would make
 * this durable, and there is no such field today.
 *
 * [date] is the record's own `date` (`yyyy-MM-dd` in the school's timezone), never a device-derived
 * one — a phone in WIB punching at a WITA school can otherwise file the evidence under yesterday.
 */
data class AttendancePunchEvidence(
    val date: String,
    val slotId: String,
    val isCheckIn: Boolean,
    val photoFilePath: String?,
    val note: String?,
    val reasonCode: String?,
    val reasonLabel: String?,
    val recordedAtEpochMillis: Long
)
