package com.android.core.common.session.remote.dto.response

import com.google.gson.annotations.SerializedName

/**
 * Response for POST /api/auth/sign-in/social. Only the bearer [token] is consumed by the client;
 * the profile/permissions are fetched separately via get-session. The exact schema is not committed
 * in .docs/openapi.yaml — extend this if the backend returns more fields we need.
 */
data class SocialSignInResponse(
    @SerializedName("token")
    val token: String? = null,
)
