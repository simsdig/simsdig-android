package com.android.feature.attendance.data.local

import com.google.gson.annotations.SerializedName

/**
 * Device-local copy of what was sent with a punch: no self-service payload returns the punch photo.
 *
 * [date] is the record's own school-timezone date, never device-derived (WIB phone, WITA school).
 * Saved as JSON with explicit keys: R8 renames fields, and a renamed key cannot be read back after an update.
 */
data class AttendancePunchEvidence(
    @field:SerializedName("date") val date: String,
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("isCheckIn") val isCheckIn: Boolean,
    @field:SerializedName("photoFilePath") val photoFilePath: String?,
    @field:SerializedName("note") val note: String?,
    @field:SerializedName("recordedAtEpochMillis") val recordedAtEpochMillis: Long
)
