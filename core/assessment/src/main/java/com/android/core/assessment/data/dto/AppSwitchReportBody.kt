package com.android.core.assessment.data.dto

import com.google.gson.annotations.SerializedName

/** A leave report's id (SG-307): Core counts an id once, so a resend after a lost reply counts nothing. */
data class AppSwitchReportBody(
    @SerializedName("reportId") val reportId: String,
)
