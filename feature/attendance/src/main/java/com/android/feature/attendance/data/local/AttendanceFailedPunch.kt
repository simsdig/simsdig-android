package com.android.feature.attendance.data.local

import com.google.gson.annotations.SerializedName

/**
 * A queued punch the server ultimately **refused** — kept so the refusal can be shown instead of
 * disappearing.
 *
 * The queue replays a punch as an offline one, judged by the phone's time at the tap, but the server
 * still refuses one that arrives after its day has ended (`ATTENDANCE_OFFLINE_DAY_ENDED`) or whose
 * phone time runs ahead of the server. That rejection used to drop the entry and its photo on the
 * floor with the reader still holding a toast that said the punch would be sent automatically — and
 * the day-close job then filed them as Alfa. An entry lands here instead, and stays until the reader
 * has actually seen it.
 *
 * [photoFilePath] is deliberately still owned by this record: the photo is the only proof the punch
 * was ever attempted, so it outlives the queue entry and is deleted only when the reader dismisses
 * the failure (see [AttendanceFailedPunchStore.remove]).
 *
 * Saved as JSON, so every field names its own key: a minified build renames fields, and a key that
 * moves with each build cannot be read back once the app is updated.
 */
data class AttendanceFailedPunch(
    @field:SerializedName("clientRequestId") val clientRequestId: String,
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("isCheckIn") val isCheckIn: Boolean,
    @field:SerializedName("note") val note: String?,
    @field:SerializedName("photoFilePath") val photoFilePath: String?,
    /** The server's own wording for the refusal, when it sent one — never invented here. */
    @field:SerializedName("message") val message: String?,
    @field:SerializedName("queuedAtEpochMillis") val queuedAtEpochMillis: Long,
    @field:SerializedName("failedAtEpochMillis") val failedAtEpochMillis: Long
)
