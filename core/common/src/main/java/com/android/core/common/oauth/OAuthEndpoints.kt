package com.android.core.common.oauth

/**
 * A school's endpoints from its discovery document, read per school rather than hard-coded.
 * [revocationEndpoint] may be null: sign-out then clears the device and lets the refresh token expire.
 */
data class OAuthEndpoints(
    val issuer: String,
    val authorizationEndpoint: String,
    val tokenEndpoint: String,
    val revocationEndpoint: String?,
)
