package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `exam-attempt-location-request` — payload for `POST /exam-attempts/{attemptId}/location` (AND-53). */
data class ExamAttemptLocationRequestDto(
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
)
