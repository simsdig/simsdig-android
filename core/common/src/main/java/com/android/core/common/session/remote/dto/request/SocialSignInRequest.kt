package com.android.core.common.session.remote.dto.request

import com.google.gson.annotations.SerializedName

/**
 * Body for POST /api/auth/sign-in/social:
 * `{ "provider": "google", "idToken": { "token": "<googleIdToken>" } }`
 */
data class SocialSignInRequest(
    @SerializedName("provider")
    val provider: String = "google",
    @SerializedName("idToken")
    val idToken: IdTokenBody,
)

data class IdTokenBody(
    @SerializedName("token")
    val token: String,
)
