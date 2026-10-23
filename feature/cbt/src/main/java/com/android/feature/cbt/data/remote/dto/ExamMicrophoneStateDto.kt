package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ExamMicrophoneStateDto(
    @SerializedName("unmuted") val unmuted: Boolean? = null,
)
