package com.android.core.common.oauth

/**
 * Where one school's authorization server lives, as its own discovery document states it.
 *
 * Read per school rather than assembled from a known path: the paths happen to be identical on
 * every instance today, but the document is the contract SG-2 publishes and hard-coding around it
 * would make a server-side move an app release.
 *
 * [revocationEndpoint] is nullable because a document may omit it. Sign-out then clears the device
 * and lets the refresh token expire on its own rather than failing in front of the user.
 */
data class OAuthEndpoints(
    val issuer: String,
    val authorizationEndpoint: String,
    val tokenEndpoint: String,
    val revocationEndpoint: String?,
)
