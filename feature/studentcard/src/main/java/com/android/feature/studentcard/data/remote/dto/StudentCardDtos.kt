package com.android.feature.studentcard.data.remote.dto

import com.google.gson.annotations.SerializedName

data class StudentCardEligibilityResponse(
    @SerializedName("success") val success: Boolean?,
    @SerializedName("message") val message: String?,
    @SerializedName("result") val result: StudentCardEligibilityDto?,
)

data class StudentCardEligibilityDto(
    @SerializedName("status") val status: String?,

    @SerializedName("eligible") val eligible: Boolean?,

    /** Counts the profile photo too. */
    @SerializedName("missingCount") val missingCount: Int?,

    @SerializedName("photoMissing") val photoMissing: Boolean?,
)
