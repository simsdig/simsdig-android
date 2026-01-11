package com.android.data.source.remote.dto.response

import com.google.gson.annotations.SerializedName

data class SignOutResponse(
    @SerializedName("success")
    val success: Boolean? = null,
)

