package com.android.feature.attendance.domain.model

/**
 * A status the caller may fill for themselves (KB SG-A-12 rules 26 to 30), exactly as `/me/config`
 * offers it: already narrowed to their roles, with the admin's evidence policy applied.
 */
data class SubmittableStatus(
    val status: AttendanceOutcome,
    val label: String,
    /** The admin's policy for this status (rule 89). The note is optional in every case. */
    val requiresEvidence: Boolean,
    /** False for Izin, which is filed one day at a time (rule 26). */
    val allowsRange: Boolean
)

/**
 * Body for POST /attendance/me/submissions. [from] and [to] are school-zone `yyyy-MM-dd` dates, both
 * included; [photoKey] is the staging key `/presigned` returned for type ATTENDANCE, uploaded by
 * the same account.
 */
data class AttendanceSubmissionRequest(
    val status: AttendanceOutcome,
    val from: String,
    val to: String,
    val photoKey: String? = null,
    val note: String? = null
)
