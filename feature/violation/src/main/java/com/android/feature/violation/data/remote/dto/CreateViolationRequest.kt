package com.android.feature.violation.data.remote.dto

import com.google.gson.annotations.SerializedName

data class CreateViolationRequest(
    @field:SerializedName("violationTypeId") val violationTypeId: String,
    @field:SerializedName("studentIds") val studentIds: List<String>,
    @field:SerializedName("date") val date: String,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName("photos") val photos: List<String> = emptyList()
)
