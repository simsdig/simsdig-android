package com.android.core.common.oauth

import com.android.core.common.Resource
import com.android.core.common.oauth.remote.OAuthApiService
import com.android.core.common.oauth.remote.dto.OpenIdConfigurationDto
import com.android.core.common.oauth.remote.dto.TokenResponseDto
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/**
 * The client half of the OAuth2 flow (SG-4): reading a school's discovery document, spending the
 * one-time code, rotating the refresh token, and handing it back at sign-out.
 *
 * Two things here are worth more than the rest. **A refusal is not the same as a failure**: only
 * the server saying the credential itself is finished may sign the user out, and a 429 or a 5xx has
 * to leave the tokens exactly where they are — the opposite mistake logs a school out every time
 * their connection wobbles. And **the endpoints have to belong to the school they came from**,
 * because the token endpoint is where a one-time code is sent.
 */
class OAuthRepositoryImplTest {

    private val school = "https://sims.sman1samarinda.sch.id/"
    private val now = 1_700_000_000_000L

    private val api = FakeOAuthApi()
    private val repository = OAuthRepositoryImpl(api, now = { now })

    private class FakeOAuthApi : OAuthApiService {

        var discovery: () -> Response<OpenIdConfigurationDto> = {
            Response.success(
                OpenIdConfigurationDto(
                    issuer = "https://sims.sman1samarinda.sch.id/api/auth",
                    authorizationEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/authorize",
                    tokenEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/token",
                    revocationEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/revoke",
                )
            )
        }

        var token: () -> Response<TokenResponseDto> = {
            Response.success(
                TokenResponseDto(
                    accessToken = "access-1",
                    tokenType = "Bearer",
                    expiresIn = 3600,
                    refreshToken = "refresh-1",
                    scope = "openid profile offline_access",
                )
            )
        }

        val discoveryUrls = mutableListOf<String>()
        val tokenCalls = mutableListOf<Pair<String, Map<String, String>>>()
        val revocations = mutableListOf<Pair<String, Map<String, String>>>()

        override suspend fun discover(url: String): Response<OpenIdConfigurationDto> {
            discoveryUrls += url
            return discovery()
        }

        override suspend fun token(
            url: String,
            fields: Map<String, String>,
        ): Response<TokenResponseDto> {
            tokenCalls += url to fields
            return token()
        }

        override suspend fun revoke(url: String, fields: Map<String, String>): Response<Unit> {
            revocations += url to fields
            return Response.success(Unit)
        }
    }

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaTypeOrNull())

    // region discovery

    @Test
    fun `the document is read from the school's own issuer path`() = runTest {
        val endpoints = repository.endpoints(school)

        assertEquals(
            "https://sims.sman1samarinda.sch.id/api/auth/.well-known/openid-configuration",
            api.discoveryUrls.single(),
        )
        assertEquals(
            "https://sims.sman1samarinda.sch.id/api/auth/oauth2/token",
            endpoints.data?.tokenEndpoint,
        )
    }

    /**
     * Once per process. Re-reading it before every exchange would put a second round trip in front
     * of every sign-in and every refresh — including the refresh a queued request is waiting behind.
     */
    @Test
    fun `a school's endpoints are read once and remembered`() = runTest {
        repository.endpoints(school)
        repository.endpoints(school)

        assertEquals(1, api.discoveryUrls.size)
    }

    /**
     * The one-time code is sent to the token endpoint. A document naming another host would be
     * telling this app where to deliver a credential, so the answer is that the school has none.
     */
    @Test
    fun `an endpoint on another host is refused, and nothing is cached`() = runTest {
        api.discovery = {
            Response.success(
                OpenIdConfigurationDto(
                    issuer = "https://sims.sman1samarinda.sch.id/api/auth",
                    authorizationEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/authorize",
                    tokenEndpoint = "https://attacker.example/api/auth/oauth2/token",
                )
            )
        }

        val result = repository.endpoints(school)

        assertTrue(result is Resource.Error)
        assertEquals("Sekolah ini belum bisa menerima proses masuk dari aplikasi", result.message)

        repository.endpoints(school)
        assertEquals("a refused document must not be remembered as an answer", 2, api.discoveryUrls.size)
    }

    @Test
    fun `a school without the endpoints yet reports the status it answered with`() = runTest {
        api.discovery = { Response.error(404, errorBody("")) }

        val result = repository.endpoints(school)

        assertEquals("Terjadi kesalahan: 404", result.message)
    }

    @Test
    fun `a document with no revocation endpoint is still usable`() = runTest {
        api.discovery = {
            Response.success(
                OpenIdConfigurationDto(
                    issuer = "https://sims.sman1samarinda.sch.id/api/auth",
                    authorizationEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/authorize",
                    tokenEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/token",
                    revocationEndpoint = null,
                )
            )
        }

        val endpoints = repository.endpoints(school)

        assertTrue(endpoints is Resource.Success)
        assertNull(endpoints.data?.revocationEndpoint)
    }

    // endregion

    // region the code exchange

    @Test
    fun `the code is spent with the verifier, the client id and the redirect it was issued for`() = runTest {
        val tokens = repository.exchangeCode(school, code = "code-1", codeVerifier = "verifier-1")

        val (url, fields) = api.tokenCalls.single()
        assertEquals("https://sims.sman1samarinda.sch.id/api/auth/oauth2/token", url)
        assertEquals("authorization_code", fields["grant_type"])
        assertEquals("android", fields["client_id"])
        assertEquals("code-1", fields["code"])
        assertEquals("verifier-1", fields["code_verifier"])
        assertEquals("https://simsdig.janjianaja.net/callback", fields["redirect_uri"])
        // RFC 8707. The server refuses it outright, and the one value it would accept turns the
        // access token into a JWT that cannot be revoked.
        assertNull("a resource parameter is refused with invalid_target", fields["resource"])

        assertEquals("access-1", tokens.data?.accessToken)
        assertEquals("refresh-1", tokens.data?.refreshToken)
        assertEquals("the expiry is computed here, never read out of the token", now + 3_600_000L, tokens.data?.expiresAtMillis)
    }

    /**
     * A grant that came back without `offline_access`. The session would die in an hour with no way
     * to renew it, so it is refused now rather than half an hour into a lesson.
     */
    @Test
    fun `a pair with no refresh token is not a session`() = runTest {
        api.token = {
            Response.success(TokenResponseDto(accessToken = "access-1", expiresIn = 3600))
        }

        val result = repository.exchangeCode(school, "code-1", "verifier-1")

        assertTrue(result is Resource.Error)
        assertEquals("Server tidak mengembalikan sesi yang lengkap", result.message)
    }

    @Test
    fun `a code already spent says so in words a reader can act on`() = runTest {
        api.token = {
            Response.error(400, errorBody("""{"error":"invalid_grant","error_description":"code expired"}"""))
        }

        val result = repository.exchangeCode(school, "code-1", "verifier-1")

        assertEquals("Proses masuk sudah kedaluwarsa, silakan coba lagi", result.message)
    }

    @Test
    fun `any other refusal reports one message, with the detail left in the log`() = runTest {
        api.token = {
            Response.error(400, errorBody("""{"error":"invalid_request","error_description":"missing code_verifier"}"""))
        }

        val result = repository.exchangeCode(school, "code-1", "verifier-1")

        assertEquals("Gagal menyelesaikan proses masuk", result.message)
    }

    @Test
    fun `an exchange that cannot reach the school reads as a connection problem`() = runTest {
        api.token = { throw IOException("no network") }

        val result = repository.exchangeCode(school, "code-1", "verifier-1")

        assertEquals("Masalah koneksi internet", result.message)
    }

    // endregion

    // region the refresh, where a refusal costs the session

    @Test
    fun `a rotated pair comes back with its own expiry`() = runTest {
        api.token = {
            Response.success(
                TokenResponseDto(
                    accessToken = "access-2",
                    expiresIn = 3600,
                    refreshToken = "refresh-2",
                )
            )
        }

        val outcome = repository.refresh(school, "refresh-1")

        val (_, fields) = api.tokenCalls.single()
        assertEquals("refresh_token", fields["grant_type"])
        assertEquals("refresh-1", fields["refresh_token"])
        assertEquals("android", fields["client_id"])

        val refreshed = outcome as RefreshOutcome.Refreshed
        assertEquals("access-2", refreshed.tokens.accessToken)
        assertEquals("refresh-2", refreshed.tokens.refreshToken)
        assertEquals(now + 3_600_000L, refreshed.tokens.expiresAtMillis)
    }

    /** Revoked from the account security menu, expired, replayed, or a deactivated account. */
    @Test
    fun `invalid_grant is the session being over`() = runTest {
        api.token = { Response.error(400, errorBody("""{"error":"invalid_grant"}""")) }

        assertEquals(RefreshOutcome.Refused, repository.refresh(school, "refresh-1"))
    }

    @Test
    fun `a disabled client is over too`() = runTest {
        api.token = { Response.error(400, errorBody("""{"error":"invalid_client"}""")) }

        assertEquals(RefreshOutcome.Refused, repository.refresh(school, "refresh-1"))
    }

    /**
     * Better Auth's own limiter: 20 requests a minute per client. Signing the user out over it
     * would turn a busy minute into a re-login.
     */
    @Test
    fun `a rate-limited refresh keeps the session`() = runTest {
        api.token = { Response.error(429, errorBody("""{"message":"Too many requests"}""")) }

        assertTrue(repository.refresh(school, "refresh-1") is RefreshOutcome.Failed)
    }

    @Test
    fun `a server error keeps the session`() = runTest {
        api.token = { Response.error(503, errorBody("")) }

        assertTrue(repository.refresh(school, "refresh-1") is RefreshOutcome.Failed)
    }

    @Test
    fun `a dropped connection keeps the session`() = runTest {
        api.token = { throw IOException("no network") }

        assertTrue(repository.refresh(school, "refresh-1") is RefreshOutcome.Failed)
    }

    /** A school whose document cannot be read is not a school that refused the credential. */
    @Test
    fun `a refresh with no readable document fails without signing anyone out`() = runTest {
        api.discovery = { Response.error(500, errorBody("")) }

        assertTrue(repository.refresh(school, "refresh-1") is RefreshOutcome.Failed)
        assertTrue("nothing may be sent to an endpoint that was never read", api.tokenCalls.isEmpty())
    }

    // endregion

    // region sign-out

    @Test
    fun `signing out hands the refresh token back, hinting where to look for it`() = runTest {
        repository.revoke(school, "refresh-1")

        val (url, fields) = api.revocations.single()
        assertEquals("https://sims.sman1samarinda.sch.id/api/auth/oauth2/revoke", url)
        assertEquals("refresh-1", fields["token"])
        assertEquals("refresh_token", fields["token_type_hint"])
        assertEquals("android", fields["client_id"])
    }

    /**
     * Best effort by design. The device is signed out either way, and a user who asked to leave
     * must not be held on the screen because a server did not answer.
     */
    @Test
    fun `a revocation that throws is swallowed`() = runTest {
        api.discovery = { throw IOException("no network") }

        repository.revoke(school, "refresh-1")

        assertTrue(api.revocations.isEmpty())
    }

    // endregion
}
