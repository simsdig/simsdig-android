package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `result` payload of `GET /exam-attempts/{attemptId}/mic` (AND-52). */
data class ExamMicrophoneStateDto(
    @SerializedName("unmuted") val unmuted: Boolean? = null,
)
