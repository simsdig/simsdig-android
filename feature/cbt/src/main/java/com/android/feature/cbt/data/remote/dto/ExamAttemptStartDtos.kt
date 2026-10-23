package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** [latitude]/[longitude] are required by the server when `requireLocation` is true (AND-53). */
data class ExamAttemptStartRequestDto(
    @SerializedName("passcode") val passcode: String? = null,
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("surface") val surface: String = "MOBILE",
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("integrityToken") val integrityToken: String? = null,
    @SerializedName("integritySignals") val integritySignals: List<String>? = null,
)

data class ExamAttemptDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("examId") val examId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
)
