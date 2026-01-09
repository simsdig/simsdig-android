package com.android.data.source.remote.dto.request

import com.google.gson.annotations.SerializedName

data class SignOutRequest(
    @SerializedName("success")
    val success: Boolean = true
)