package com.android.feature.attendance.domain.model

data class SubmittableStatus(
    val status: AttendanceOutcome,
    val label: String,
    val requiresEvidence: Boolean,
    val allowsRange: Boolean
)

data class AttendanceSubmissionRequest(
    val status: AttendanceOutcome,
    val from: String,
    val to: String,
    val photoKey: String? = null,
    val note: String? = null
)
