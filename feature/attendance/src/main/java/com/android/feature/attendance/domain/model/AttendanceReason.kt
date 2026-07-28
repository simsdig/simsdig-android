package com.android.feature.attendance.domain.model

/** A row from the school's reason catalogue, as returned in config — never hardcoded client-side. */
data class AttendanceReason(
    val id: String,
    val code: String,
    val label: String,
    val requiresEvidence: Boolean
)
