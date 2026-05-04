package com.android.data.source.remote.dto.response

import com.android.data.source.remote.dto.response.common.LocationDto
import com.google.gson.annotations.SerializedName

data class LocationListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result")  val result:  List<LocationDto>? = null,
    @field:SerializedName("errors")  val errors:  List<String?>? = null
)
