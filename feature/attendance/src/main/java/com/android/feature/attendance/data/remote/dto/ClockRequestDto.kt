package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ClockRequestDto(

    @field:SerializedName("method")
    val method: String? = null,

    @field:SerializedName("lat")
    val latitude: Double? = null,

    @field:SerializedName("lng")
    val longitude: Double? = null,

    @field:SerializedName("memo")
    val memo: String? = null,

    @field:SerializedName("image")
    val image: String? = null,

    @field:SerializedName("status")
    val status: String? = null
)
