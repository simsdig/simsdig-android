package com.android.core.common.oauth

import com.android.core.common.Resource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The boundary an attacker-supplied link arrives at (SG-4).
 *
 * Any app on the device, and any web page, can send this handset to
 * `https://simsdig.janjianaja.net/callback`. What stops that from meaning anything is the `state`
 * this device generated: it is compared before a code is believed, and the code is worthless to
 * anyone who does not also hold the verifier that never left.
 */
class CompleteSignInUseCaseTest {

    private val school = "https://sims.sman1samarinda.sch.id/"
    private val now = 1_700_000_000_000L

    private val tokens = RecordingTokenStore()
    private val oauth = StubOAuthRepository()
    private val pending = InMemoryPendingAuthorizations()
    private var savedSchool: String? = null

    private val session = OAuthSessionManager(
        tokenStore = tokens,
        refreshCoordinator = TokenRefreshCoordinator(tokens) { RefreshOutcome.Failed() },
        repository = oauth,
        currentBaseUrl = { savedSchool },
        saveBaseUrl = { url ->
            assertNull("the school is written before the pair, never after", tokens.stored)
            savedSchool = url
        },
        now = { now },
    )

    private val useCase = CompleteSignInUseCase(session, pending, now = { now })

    private class RecordingTokenStore : TokenStore {
        var stored: OAuthTokens? = null
        override suspend fun load(): OAuthTokens? = stored
        override suspend fun save(tokens: OAuthTokens) { stored = tokens }
        override suspend fun clear() { stored = null }
    }

    private class StubOAuthRepository : OAuthRepository {
        var answer: () -> Resource<OAuthTokens> = {
            Resource.Success(OAuthTokens("access-1", "refresh-1", Long.MAX_VALUE))
        }
        val exchanges = mutableListOf<Triple<String, String, String>>()

        override suspend fun endpoints(baseUrl: String) = Resource.Error<OAuthEndpoints>("unused")

        override suspend fun exchangeCode(
            baseUrl: String,
            code: String,
            codeVerifier: String,
        ): Resource<OAuthTokens> {
            exchanges += Triple(baseUrl, code, codeVerifier)
            return answer()
        }

        override suspend fun refresh(baseUrl: String, refreshToken: String) = RefreshOutcome.Failed()

        override suspend fun revoke(baseUrl: String, refreshToken: String) = Unit
    }

    private class InMemoryPendingAuthorizations : PendingAuthorizationStore {
        var stored: PendingAuthorization? = null
        var expired = false
        override suspend fun save(pending: PendingAuthorization) { stored = pending }
        override suspend fun load(nowMillis: Long) = if (expired) null else stored
        override suspend fun clear() { stored = null }
    }

    private fun awaiting(state: String = "state-1", verifier: String = "verifier-1") {
        pending.stored = PendingAuthorization(
            state = state,
            codeVerifier = verifier,
            baseUrl = school,
            startedAtMillis = now,
        )
    }

    private fun callback(code: String = "code-1", state: String = "state-1") =
        "${OAuthAuthorization.REDIRECT_URI}?code=$code&state=$state"

    @Test
    fun `a matching callback is exchanged and the pair is stored`() = runTest {
        awaiting()

        val outcome = useCase(callback())

        assertEquals(SignInOutcome.SignedIn(school), outcome)
        assertEquals(Triple(school, "code-1", "verifier-1"), oauth.exchanges.single())
        assertEquals("access-1", tokens.stored?.accessToken)
        assertEquals(school, savedSchool)
    }

    /**
     * A device last signed into another school still has that school on disk. Were the new pair
     * stored first, a process death before the school is written would send it there on relaunch.
     */
    @Test
    fun `a pair left from another school is dropped before the new school is recorded`() = runTest {
        savedSchool = "https://another-school.example/"
        tokens.stored = OAuthTokens("old-access", "old-refresh", Long.MAX_VALUE)
        awaiting()

        useCase(callback())

        assertEquals(school, savedSchool)
        assertEquals("access-1", tokens.stored?.accessToken)
    }

    @Test
    fun `a failed exchange leaves the recorded school alone`() = runTest {
        savedSchool = "https://another-school.example/"
        oauth.answer = { Resource.Error("invalid_grant") }
        awaiting()

        useCase(callback())

        assertEquals("https://another-school.example/", savedSchool)
        assertNull(tokens.stored)
    }

    /**
     * A forged callback must not be exchanged — and must not cancel the sign-in the user is in the
     * middle of either, which is why what is pending survives it.
     */
    @Test
    fun `a callback with the wrong state is ignored, and what is pending stays`() = runTest {
        awaiting()

        val outcome = useCase(callback(state = "somebody-elses-state"))

        assertEquals(SignInOutcome.Ignored, outcome)
        assertTrue(oauth.exchanges.isEmpty())
        assertEquals("state-1", pending.stored?.state)
    }

    /** An error carrying the wrong state is discarded too, or it could abort a real sign-in. */
    @Test
    fun `a refusal with the wrong state cannot cancel a sign-in`() = runTest {
        awaiting()

        val outcome = useCase(
            "${OAuthAuthorization.REDIRECT_URI}?error=access_denied&state=somebody-elses-state"
        )

        assertEquals(SignInOutcome.Ignored, outcome)
        assertEquals("state-1", pending.stored?.state)
    }

    @Test
    fun `a link that is not the callback at all is ignored`() = runTest {
        awaiting()

        assertEquals(SignInOutcome.Ignored, useCase("https://sims.sman1samarinda.sch.id/announcements/1"))
        assertTrue(oauth.exchanges.isEmpty())
    }

    @Test
    fun `a callback with nothing in flight is ignored`() = runTest {
        val outcome = useCase(callback())

        assertEquals(SignInOutcome.Ignored, outcome)
        assertTrue(oauth.exchanges.isEmpty())
    }

    /** A tab left open past the code's ten minutes. There is nothing left to exchange. */
    @Test
    fun `a request that has expired is not exchanged`() = runTest {
        awaiting()
        pending.expired = true

        assertEquals(SignInOutcome.Ignored, useCase(callback()))
        assertTrue(oauth.exchanges.isEmpty())
    }

    @Test
    fun `a user who backed out is told so, in words`() = runTest {
        awaiting()

        val outcome = useCase("${OAuthAuthorization.REDIRECT_URI}?error=access_denied&state=state-1")

        assertEquals(SignInOutcome.Refused("Proses masuk dibatalkan"), outcome)
        assertNull("a refused request is finished, not waiting", pending.stored)
    }

    @Test
    fun `a school that refused for its own reason says something a reader can repeat`() = runTest {
        awaiting()

        val outcome = useCase("${OAuthAuthorization.REDIRECT_URI}?error=server_error&state=state-1")

        assertEquals(SignInOutcome.Refused("Sekolah menolak permintaan masuk ini"), outcome)
    }

    @Test
    fun `an exchange the server refuses surfaces its message and stores nothing`() = runTest {
        awaiting()
        oauth.answer = { Resource.Error("Proses masuk sudah kedaluwarsa, silakan coba lagi") }

        val outcome = useCase(callback())

        assertEquals(SignInOutcome.Failed("Proses masuk sudah kedaluwarsa, silakan coba lagi"), outcome)
        assertNull(tokens.stored)
    }

    /**
     * The code is spent the moment it is sent. The server refuses a reused one and deletes the
     * tokens it already issued for it, so a second attempt could not recover a failed sign-in — it
     * could only destroy a successful one.
     */
    @Test
    fun `a failed exchange leaves no code behind to be replayed`() = runTest {
        awaiting()
        oauth.answer = { Resource.Error("Gagal menyelesaikan proses masuk") }

        useCase(callback())

        assertNull(pending.stored)
    }
}
