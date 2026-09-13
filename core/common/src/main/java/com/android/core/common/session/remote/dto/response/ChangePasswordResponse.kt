package com.android.core.common.session.remote.dto.response

import com.google.gson.annotations.SerializedName

/**
 * `PATCH api/users/me/password` answers the ordinary API envelope with a null `result`. Only
 * [success] is read; there is no token to keep, because the route deliberately leaves the calling
 * session alive.
 */
data class ChangePasswordResponse(
    @SerializedName("success")
    val success: Boolean? = null,

    @SerializedName("message")
    val message: String? = null,
)
