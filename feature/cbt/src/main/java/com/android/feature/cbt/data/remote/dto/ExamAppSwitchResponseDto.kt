package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `result` payload of `POST /exam-attempts/{attemptId}/app-switch` (AND-51). */
data class ExamAppSwitchResultDto(
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
    @SerializedName("remainingWarnings") val remainingWarnings: Int? = null,
    @SerializedName("locked") val locked: Boolean? = null,
)
