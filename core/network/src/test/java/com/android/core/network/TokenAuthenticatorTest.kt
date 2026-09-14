package com.android.core.network

import android.util.Log
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.oauth.OAuthTokens
import com.android.core.common.oauth.RefreshOutcome
import com.android.core.common.session.AuthPreferences
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * What a 401 turns into, for the request that got it (SG-4).
 *
 * The contract the screens rely on is the last case: a 401 that reaches a caller means the session
 * is over and a redirect is coming. A refresh that merely failed on the network must therefore not
 * come back as that 401 — it comes back as the connection problem it is.
 */
class TokenAuthenticatorTest {

    private val session = mockk<OAuthSessionManager>()
    private val authPreferences = mockk<AuthPreferences>(relaxed = true)
    private val authenticator = TokenAuthenticator(session, authPreferences)

    // `:core:network` does not stub android.util.Log for unit tests.
    @Before
    fun silenceLog() {
        mockkStatic(Log::class)
        every { Log.d(any(), any<String>()) } returns 0
        every { Log.w(any(), any<String>()) } returns 0
        every { Log.w(any(), any<String>(), any()) } returns 0
    }

    @After
    fun restoreLog() = unmockkStatic(Log::class)

    @Test
    fun `a refreshed pair is retried with the new token`() {
        coEvery { session.refreshAfterUnauthorized("stale") } returns
            RefreshOutcome.Refreshed(OAuthTokens("fresh", "refresh-2", expiresAtMillis = 1L))

        val retry = authenticator.authenticate(null, unauthorized(request(token = "stale")))

        assertEquals("Bearer fresh", retry?.header("Authorization"))
    }

    @Test
    fun `a refused refresh ends the session and lets the 401 through`() {
        coEvery { session.refreshAfterUnauthorized(any()) } returns RefreshOutcome.Refused

        val retry = authenticator.authenticate(null, unauthorized(request(token = "stale")))

        assertNull(retry)
        coVerify(exactly = 1) { authPreferences.clear() }
    }

    /**
     * The one that used to be wrong. A token endpoint that is unreachable is not a dead session,
     * and a 401 handed to the caller would be read as one — the profile editor answers a 401 by
     * saying nothing, on the assumption that the picker is about to appear.
     */
    @Test
    fun `a refresh that could not be completed fails the request as a connection problem`() {
        val cause = IOException("timeout")
        coEvery { session.refreshAfterUnauthorized(any()) } returns RefreshOutcome.Failed(cause)

        val thrown = assertThrows(IOException::class.java) {
            authenticator.authenticate(null, unauthorized(request(token = "stale")))
        }

        assertEquals(cause, thrown.cause)
        coVerify(exactly = 0) { authPreferences.clear() }
    }

    @Test
    fun `a 401 from an auth route is left to its caller`() {
        val retry = authenticator.authenticate(
            null,
            unauthorized(request(token = "t", url = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/revoke")),
        )

        assertNull(retry)
        coVerify(exactly = 0) { session.refreshAfterUnauthorized(any()) }
    }

    @Test
    fun `a request refused twice is not refreshed again`() {
        val first = unauthorized(request(token = "stale"))
        val second = unauthorized(request(token = "fresh"), prior = first)

        val retry = authenticator.authenticate(null, second)

        assertNull(retry)
        coVerify(exactly = 0) { session.refreshAfterUnauthorized(any()) }
    }

    /** OkHttp keeps a followed redirect in the same chain; it is not a spent retry. */
    @Test
    fun `a redirect before the 401 does not count as a retry`() {
        coEvery { session.refreshAfterUnauthorized("stale") } returns
            RefreshOutcome.Refreshed(OAuthTokens("fresh", "refresh-2", expiresAtMillis = 1L))
        val redirect = response(request(token = "stale"), code = 302)
        val refused = unauthorized(request(token = "stale"), prior = redirect)

        val retry = authenticator.authenticate(null, refused)

        assertEquals("Bearer fresh", retry?.header("Authorization"))
    }

    private fun request(
        token: String,
        url: String = "https://sims.sman1samarinda.sch.id/api/users/me",
    ) = Request.Builder().url(url).header("Authorization", "Bearer $token").build()

    private fun unauthorized(request: Request, prior: Response? = null) =
        response(request, code = 401, prior = prior)

    private fun response(request: Request, code: Int, prior: Response? = null) =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("")
            .body("".toResponseBody())
            .priorResponse(prior?.newBuilder()?.body(null)?.build())
            .build()
}
