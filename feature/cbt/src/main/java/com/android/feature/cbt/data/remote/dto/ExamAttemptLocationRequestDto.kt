package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ExamAttemptLocationRequestDto(
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
)
