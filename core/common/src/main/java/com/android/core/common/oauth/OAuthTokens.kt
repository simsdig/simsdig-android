package com.android.core.common.oauth

/**
 * What `POST /api/auth/oauth2/token` hands back, reduced to the fields the app acts on.
 *
 * The server issues an **opaque** access token, not a JWT, so nothing here is parsed for claims:
 * identity and permissions come from the API, never from the token string. [expiresAtMillis] is the
 * only reason an expiry is tracked at all, and it is computed locally from `expires_in` rather than
 * read out of the token.
 *
 * `id_token` is deliberately absent. The plugin mints one because the `openid` scope is requested,
 * but the app has no use for its claims and storing a third credential only widens what a device
 * compromise yields.
 */
data class OAuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
) {
    /**
     * Treats a token as spent slightly before the server does. A request that leaves here with
     * seconds left on the clock can still arrive expired, and the 401 that follows costs a round
     * trip; refreshing early is cheaper than retrying late.
     */
    fun isExpired(nowMillis: Long, skewMillis: Long = DEFAULT_SKEW_MILLIS): Boolean =
        nowMillis >= expiresAtMillis - skewMillis

    companion object {
        /** One minute, comfortably longer than a slow request on a school Wi-Fi network. */
        const val DEFAULT_SKEW_MILLIS: Long = 60_000L

        /**
         * Builds the stored shape from a token response. [expiresInSeconds] is what the server
         * sent; the wall clock is passed in so a caller under test is not at the mercy of the
         * device clock.
         */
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
