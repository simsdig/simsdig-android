package com.android.feature.violation.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ReviewViolationRequest(
    @field:SerializedName("status") val status: String,
    @field:SerializedName("note") val note: String? = null
)
