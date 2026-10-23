package com.android.feature.qrscan.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `{ "payload": "<decoded string>" }` — the QR string exactly as the camera read it. */
data class QrScanRequest(
    @SerializedName("payload") val payload: String,
)

/**
 * The success envelope. `errors`/`meta` are omitted on purpose: a refusal arrives as a non-2xx body
 * that is read straight off `errorBody()` (see `QrScanErrors`), so the only envelope this DTO ever
 * has to model is the successful one.
 */
data class QrScanResponse(
    @SerializedName("success") val success: Boolean?,
    @SerializedName("message") val message: String?,
    @SerializedName("result") val result: QrScanResultDto?,
)

/**
 * `type` names the branch the server took; the matching key carries that branch's payload. Every
 * key is nullable — a build that predates a type simply finds none of its keys populated, which is
 * exactly the case the mapper degrades to "unsupported" rather than failing on.
 */
data class QrScanResultDto(
    @SerializedName("type") val type: String?,
    @SerializedName("courseAttendance") val courseAttendance: CourseAttendanceScanDto?,
)

data class CourseAttendanceScanDto(
    @SerializedName("attendanceId") val attendanceId: String?,
    @SerializedName("sessionId") val sessionId: String?,
    @SerializedName("courseId") val courseId: String?,
    @SerializedName("courseTitle") val courseTitle: String?,
    /** ISO `yyyy-MM-dd`. */
    @SerializedName("date") val date: String?,
    /** `PRESENT | SICK | PERMIT | ABSENT | DISPENSATION`. */
    @SerializedName("status") val status: String?,
)
