package com.android.core.assessment.data.dto

import com.google.gson.annotations.SerializedName

data class AppSwitchResultDto(
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
    @SerializedName("remainingWarnings") val remainingWarnings: Int? = null,
    @SerializedName("locked") val locked: Boolean? = null,
)
