package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ExamIntegrityViolationRequestDto(
    @SerializedName("reason") val reason: String,
    @SerializedName("detail") val detail: String? = null,
)

data class ExamIntegrityViolationResultDto(
    @SerializedName("recorded") val recorded: Boolean? = null,
    @SerializedName("violationCount") val violationCount: Int? = null,
)
