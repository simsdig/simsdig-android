package com.android.feature.qrscan.data.remote.dto

import com.google.gson.annotations.SerializedName

data class QrScanRequest(
    @SerializedName("payload") val payload: String,
)

data class QrScanResponse(
    @SerializedName("success") val success: Boolean?,
    @SerializedName("message") val message: String?,
    @SerializedName("result") val result: QrScanResultDto?,
)

data class QrScanResultDto(
    @SerializedName("type") val type: String?,
    @SerializedName("courseAttendance") val courseAttendance: CourseAttendanceScanDto?,
)

data class CourseAttendanceScanDto(
    @SerializedName("attendanceId") val attendanceId: String?,
    @SerializedName("sessionId") val sessionId: String?,
    @SerializedName("courseId") val courseId: String?,
    @SerializedName("courseTitle") val courseTitle: String?,
    @SerializedName("date") val date: String?,
    @SerializedName("status") val status: String?,
)
