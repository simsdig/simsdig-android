package com.android.core.common.oauth.remote.dto

import com.google.gson.annotations.SerializedName

/** The OAuth token shape for both grants, not Core's envelope. `id_token` is deliberately not declared. */
data class TokenResponseDto(

    @field:SerializedName("access_token")
    val accessToken: String? = null,

    @field:SerializedName("token_type")
    val tokenType: String? = null,

    @field:SerializedName("expires_in")
    val expiresIn: Long? = null,

    @field:SerializedName("refresh_token")
    val refreshToken: String? = null,

    @field:SerializedName("scope")
    val scope: String? = null
)
