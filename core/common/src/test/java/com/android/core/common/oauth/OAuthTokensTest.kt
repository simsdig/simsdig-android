package com.android.core.common.oauth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The expiry arithmetic decides whether a request goes out with a token the server has already
 * stopped honouring, so the boundary is pinned rather than assumed.
 *
 * `expires_in` is a duration the server measures from the moment it answers; everything stored is
 * an absolute instant computed here. These fix the conversion and, more importantly, the skew that
 * makes the app refresh a little early instead of discovering the expiry through a 401.
 */
class OAuthTokensTest {

    @Test
    fun `turns the servers expires_in into an instant on this devices clock`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        assertEquals(NOW + 3_600_000L, tokens.expiresAtMillis)
    }

    @Test
    fun `carries both tokens through unchanged`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        assertEquals(ACCESS, tokens.accessToken)
        assertEquals(REFRESH, tokens.refreshToken)
    }

    @Test
    fun `is live well inside its lifetime`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        assertFalse(tokens.isExpired(NOW + 60_000L))
    }

    @Test
    fun `is spent once the instant has passed`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        assertTrue(tokens.isExpired(NOW + 3_600_001L))
    }

    @Test
    fun `counts the last minute as spent, so a slow request is not sent with a dying token`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        // 30 seconds left on the server's clock, inside the one-minute skew.
        assertTrue(tokens.isExpired(NOW + 3_570_000L))
    }

    @Test
    fun `treats the skew boundary itself as spent`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        assertTrue(tokens.isExpired(tokens.expiresAtMillis - OAuthTokens.DEFAULT_SKEW_MILLIS))
    }

    @Test
    fun `is still live one millisecond before the skew window opens`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        assertFalse(tokens.isExpired(tokens.expiresAtMillis - OAuthTokens.DEFAULT_SKEW_MILLIS - 1))
    }

    @Test
    fun `lets a caller widen the skew without touching the stored instant`() {
        val tokens = OAuthTokens.from(ACCESS, REFRESH, expiresInSeconds = 3600, nowMillis = NOW)

        assertTrue(tokens.isExpired(NOW + 3_000_000L, skewMillis = 700_000L))
        assertFalse(tokens.isExpired(NOW + 3_000_000L, skewMillis = 500_000L))
    }

    private companion object {
        const val ACCESS = "opaque-access-token"
        const val REFRESH = "opaque-refresh-token"

        /** A fixed instant, so no test depends on when it runs. */
        const val NOW = 1_756_000_000_000L
    }
}
