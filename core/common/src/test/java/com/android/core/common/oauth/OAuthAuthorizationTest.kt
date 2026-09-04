package com.android.core.common.oauth

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The callback parser is where a link written by somebody else arrives, so most of these are about
 * what it refuses rather than what it accepts.
 *
 * The App Link is a public https URL. Any app, any web page, and anyone who can get the user to tap
 * a link can hand this function a URL of their choosing. `state` is the only thing separating our
 * own callback from theirs, which is why an `error` carrying the wrong state is dropped as firmly
 * as a `code` carrying the wrong state.
 */
class OAuthAuthorizationTest {

    // ---- building the request ----

    @Test
    fun `carries every parameter the authorization endpoint requires`() {
        val url = OAuthAuthorization.authorizeUrl(ENDPOINT, PKCE, STATE)

        assertNotNull(url)
        val query = url!!.toHttpUrl()
        assertEquals("code", query.queryParameter("response_type"))
        assertEquals("android", query.queryParameter("client_id"))
        assertEquals(OAuthAuthorization.REDIRECT_URI, query.queryParameter("redirect_uri"))
        assertEquals("openid profile offline_access", query.queryParameter("scope"))
        assertEquals(STATE, query.queryParameter("state"))
        assertEquals(PKCE.challenge, query.queryParameter("code_challenge"))
        assertEquals("S256", query.queryParameter("code_challenge_method"))
    }

    @Test
    fun `keeps a query the discovery document already put on the endpoint`() {
        val url = OAuthAuthorization.authorizeUrl("$ENDPOINT?tenant=smansa", PKCE, STATE)

        val query = url!!.toHttpUrl()
        assertEquals("smansa", query.queryParameter("tenant"))
        assertEquals("code", query.queryParameter("response_type"))
    }

    @Test
    fun `escapes the spaces between scopes, so the server reads three of them`() {
        val url = OAuthAuthorization.authorizeUrl(ENDPOINT, PKCE, STATE)!!

        assertEquals(
            "scope should travel escaped, not raw: $url",
            true,
            url.contains("scope=openid%20profile%20offline_access") ||
                url.contains("scope=openid+profile+offline_access"),
        )
    }

    @Test
    fun `refuses to build anything from an endpoint that is not a url`() {
        assertNull(OAuthAuthorization.authorizeUrl("not-a-url", PKCE, STATE))
    }

    // ---- reading the callback ----

    @Test
    fun `hands back the code when the callback is ours`() {
        val result = OAuthAuthorization.parseCallback(
            "${OAuthAuthorization.REDIRECT_URI}?code=abc123&state=$STATE",
            STATE,
        )

        assertEquals(CallbackResult.Code("abc123"), result)
    }

    @Test
    fun `drops a code that arrives with the wrong state`() {
        val result = OAuthAuthorization.parseCallback(
            "${OAuthAuthorization.REDIRECT_URI}?code=abc123&state=somebody-elses",
            STATE,
        )

        assertEquals(CallbackResult.Mismatch, result)
    }

    @Test
    fun `drops a forged refusal, so a stranger cannot cancel a sign-in in progress`() {
        val result = OAuthAuthorization.parseCallback(
            "${OAuthAuthorization.REDIRECT_URI}?error=access_denied&state=somebody-elses",
            STATE,
        )

        assertEquals(CallbackResult.Mismatch, result)
    }

    @Test
    fun `reports a genuine refusal with the reason the server gave`() {
        val result = OAuthAuthorization.parseCallback(
            "${OAuthAuthorization.REDIRECT_URI}?error=access_denied&error_description=User%20said%20no&state=$STATE",
            STATE,
        )

        assertEquals(CallbackResult.Denied("access_denied", "User said no"), result)
    }

    @Test
    fun `reports a refusal that carries no description`() {
        val result = OAuthAuthorization.parseCallback(
            "${OAuthAuthorization.REDIRECT_URI}?error=invalid_request&state=$STATE",
            STATE,
        )

        assertEquals(CallbackResult.Denied("invalid_request", null), result)
    }

    @Test
    fun `ignores a launch that carried no link at all`() {
        assertEquals(CallbackResult.NotACallback, OAuthAuthorization.parseCallback(null, STATE))
    }

    @Test
    fun `ignores a link on somebody elses host`() {
        val result = OAuthAuthorization.parseCallback(
            "https://simsdig.janjianaja.net.attacker.example/callback?code=abc123&state=$STATE",
            STATE,
        )

        assertEquals(CallbackResult.NotACallback, result)
    }

    @Test
    fun `ignores a link on our host but another path`() {
        val result = OAuthAuthorization.parseCallback(
            "https://simsdig.janjianaja.net/schools?code=abc123&state=$STATE",
            STATE,
        )

        assertEquals(CallbackResult.NotACallback, result)
    }

    @Test
    fun `ignores the plain-http twin of our callback`() {
        val result = OAuthAuthorization.parseCallback(
            "http://simsdig.janjianaja.net/callback?code=abc123&state=$STATE",
            STATE,
        )

        assertEquals(CallbackResult.NotACallback, result)
    }

    @Test
    fun `ignores our own callback when it carries neither code nor error`() {
        val result = OAuthAuthorization.parseCallback(
            "${OAuthAuthorization.REDIRECT_URI}?state=$STATE",
            STATE,
        )

        assertEquals(CallbackResult.NotACallback, result)
    }

    @Test
    fun `ignores something that is not a url`() {
        assertEquals(
            CallbackResult.NotACallback,
            OAuthAuthorization.parseCallback("coreapp://auth/callback?token=leak", STATE),
        )
    }

    private companion object {
        const val ENDPOINT = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/authorize"
        const val STATE = "the-state-this-device-sent"
        val PKCE = PkceChallenge.generate()
    }
}
