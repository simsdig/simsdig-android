package com.android.core.common.oauth

/**
 * The access token is opaque, not a JWT: identity comes from the API, and expiry is computed locally from `expires_in`.
 * `id_token` is deliberately not stored, so a device compromise yields no third credential.
 */
data class OAuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
) {
    fun isExpired(nowMillis: Long, skewMillis: Long = DEFAULT_SKEW_MILLIS): Boolean =
        nowMillis >= expiresAtMillis - skewMillis

    companion object {
        const val DEFAULT_SKEW_MILLIS: Long = 60_000L

        fun from(
            accessToken: String,
            refreshToken: String,
            expiresInSeconds: Long,
            nowMillis: Long,
        ): OAuthTokens = OAuthTokens(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtMillis = nowMillis + expiresInSeconds * 1_000L,
        )
    }
}
