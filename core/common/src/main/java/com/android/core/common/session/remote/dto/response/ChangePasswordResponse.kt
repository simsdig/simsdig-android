package com.android.core.common.session.remote.dto.response

import com.google.gson.annotations.SerializedName

/** Only [success] is read; the route leaves the calling session alive, so there is no token to keep. */
data class ChangePasswordResponse(
    @SerializedName("success")
    val success: Boolean? = null,

    @SerializedName("message")
    val message: String? = null,
)
