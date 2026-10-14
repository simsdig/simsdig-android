package com.android.core.assessment.data.dto

import com.google.gson.annotations.SerializedName

/** `result` payload of `POST /exam-attempts/{id}/app-switch` and `POST /quiz-attempts/{id}/app-switch`. */
data class AppSwitchResultDto(
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
    @SerializedName("remainingWarnings") val remainingWarnings: Int? = null,
    @SerializedName("locked") val locked: Boolean? = null,
)
