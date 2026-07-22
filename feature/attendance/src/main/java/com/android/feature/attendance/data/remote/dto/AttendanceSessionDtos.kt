package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

data class VerifyAttendanceSessionRequestDto(
    @field:SerializedName("payload")
    val payload: String
)

data class VerifyAttendanceSessionResponse(
    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("result")
    val result: VerifyAttendanceSessionResultDto? = null
)

data class VerifyAttendanceSessionResultDto(
    @field:SerializedName("message")
    val message: String? = null
)
