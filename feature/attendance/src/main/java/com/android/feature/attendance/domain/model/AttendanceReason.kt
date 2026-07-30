package com.android.feature.attendance.domain.model

/** A row from the school's reason catalogue, as returned in config — never hardcoded client-side. */
data class AttendanceReason(
    val id: String,
    val code: String,
    val label: String,
    /**
     * The server's own floor for evidence: "forces a photo, overriding the slot policy upward".
     *
     * Nothing branches on it any more — the app asks for a photo behind every declared status, since
     * `PERMIT` ("Izin") leaves this false while being exactly as much a claim to be elsewhere as
     * `SICK`. Kept because it is what the catalogue says, and the day the flag is corrected upstream
     * this is where that shows.
     */
    val requiresEvidence: Boolean
)
