package com.android.data.source.remote.dto.request

import com.google.gson.annotations.SerializedName

data class ClockRequestDto(

    @field:SerializedName("method")
    val method: String? = null,

    @field:SerializedName("lat")
    val lat: Double? = null,

    @field:SerializedName("lng")
    val lng: Double? = null,

    @field:SerializedName("memo")
    val memo: String? = null,

    @field:SerializedName("photoUrl")
    val photoUrl: String? = null
)
