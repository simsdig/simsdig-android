package com.android.data.source.remote.dto.response.common

import com.google.gson.annotations.SerializedName

data class Address(
    @field:SerializedName("province") val province: LocationDto? = null,
    @field:SerializedName("regency")  val regency:  LocationDto? = null,
    @field:SerializedName("district") val district: LocationDto? = null,
    @field:SerializedName("village")  val village:  LocationDto? = null
)

data class LocationDto(
    @field:SerializedName("code") val code: String? = null,
    @field:SerializedName("name") val name: String? = null
)
