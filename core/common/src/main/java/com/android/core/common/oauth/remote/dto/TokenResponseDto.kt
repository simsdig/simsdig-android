package com.android.core.common.oauth.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * What `POST <school>/api/auth/oauth2/token` answers with, for both grants.
 *
 * The OAuth token shape, not Core's envelope — there is no `success` or `result` to unwrap. The
 * `id_token` the server also mints is deliberately not declared: the app reads no claims out of it,
 * and a field that is never read is a credential that gets stored by accident.
 */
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
