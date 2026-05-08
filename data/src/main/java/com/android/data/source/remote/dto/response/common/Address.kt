package com.android.data.source.remote.dto.response.common

import com.google.gson.annotations.SerializedName

data class Address(
    @field:SerializedName("province") val province: LocationDto? = null,
    @field:SerializedName("regency")  val regency:  LocationDto? = null,
    @field:SerializedName("district") val district: LocationDto? = null,
    @field:SerializedName("village")  val village:  LocationDto? = null,
    @field:SerializedName("street") val street: String? = null,
    @field:SerializedName("rt") val rt: String? = null,
    @field:SerializedName("rw") val rw: String? = null,
    @field:SerializedName("country") val country: LocationDto? = null,
    @field:SerializedName("postalCode") val postalCode: String? = null
)

data class LocationDto(
    @field:SerializedName("code") val code: String? = null,
    @field:SerializedName("name") val name: String? = null
)
