package com.android.core.common.user.remote.dto.response

import com.google.gson.annotations.SerializedName

data class LocationListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<LocationDto>? = null,
    @field:SerializedName("errors") val errors: List<String?>? = null
)
