package com.android.core.common.oauth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The rule these protect is "one refresh for all queued requests".
 *
 * It is not a performance nicety. The server rotates the refresh token on every use and treats a
 * replay as a compromise, revoking the whole family, and a family is keyed by client and user — so
 * a second refresh fired by a queued request would sign the user out of every Android device they
 * own. The concurrency test is therefore the important one here, not the happy path.
 */
class TokenRefreshCoordinatorTest {

    @Test
    fun `asks the server once however many requests queue behind the refresh`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val exchange = CountingExchange(gate) { RefreshOutcome.Refreshed(FRESH) }
        val store = FakeTokenStore(STALE)
        val coordinator = TokenRefreshCoordinator(store, exchange)

        val callers = List(QUEUED) { async { coordinator.refresh(STALE.accessToken) } }
        runCurrent()
        gate.complete(Unit)
        val outcomes = callers.awaitAll()

        assertEquals(1, exchange.calls)
        assertTrue(
            "a queued caller got something other than the refreshed pair: $outcomes",
            outcomes.all { it == RefreshOutcome.Refreshed(FRESH) },
        )
    }

    @Test
    fun `stores the pair it was given, so the next request finds it`() = runTest {
        val store = FakeTokenStore(STALE)
        val coordinator = TokenRefreshCoordinator(store) { RefreshOutcome.Refreshed(FRESH) }

        coordinator.refresh(STALE.accessToken)

        assertEquals(FRESH, store.load())
        assertEquals(listOf("load", "save", "load"), store.journal)
    }

    @Test
    fun `spends the stored refresh token, not the access token`() = runTest {
        var seen: String? = null
        val coordinator = TokenRefreshCoordinator(FakeTokenStore(STALE)) { refreshToken ->
            seen = refreshToken
            RefreshOutcome.Refreshed(FRESH)
        }

        coordinator.refresh(STALE.accessToken)

        assertEquals(STALE.refreshToken, seen)
    }

    @Test
    fun `leaves the server alone when the token it holds was already replaced`() = runTest {
        val exchange = CountingExchange { RefreshOutcome.Refreshed(FRESH) }
        val coordinator = TokenRefreshCoordinator(FakeTokenStore(FRESH), exchange)

        val outcome = coordinator.refresh(staleAccessToken = STALE.accessToken)

        assertEquals(RefreshOutcome.Refreshed(FRESH), outcome)
        assertEquals(0, exchange.calls)
    }

    @Test
    fun `refreshes anyway when the caller cannot say which token it used`() = runTest {
        val exchange = CountingExchange { RefreshOutcome.Refreshed(FRESH) }
        val coordinator = TokenRefreshCoordinator(FakeTokenStore(STALE), exchange)

        coordinator.refresh(staleAccessToken = null)

        assertEquals(1, exchange.calls)
    }

    @Test
    fun `throws the credentials away when the server refuses the refresh`() = runTest {
        val store = FakeTokenStore(STALE)
        val coordinator = TokenRefreshCoordinator(store) { RefreshOutcome.Refused }

        val outcome = coordinator.refresh(STALE.accessToken)

        assertEquals(RefreshOutcome.Refused, outcome)
        assertNull(store.load())
    }

    @Test
    fun `reports no session to whoever queued behind a refusal`() = runTest {
        val store = FakeTokenStore(STALE)
        val coordinator = TokenRefreshCoordinator(store) { RefreshOutcome.Refused }
        coordinator.refresh(STALE.accessToken)

        val second = coordinator.refresh(STALE.accessToken)

        assertEquals(RefreshOutcome.NoSession, second)
    }

    @Test
    fun `keeps the tokens when the refresh merely could not be delivered`() = runTest {
        val store = FakeTokenStore(STALE)
        val coordinator = TokenRefreshCoordinator(store) { RefreshOutcome.Failed() }

        val outcome = coordinator.refresh(STALE.accessToken)

        assertTrue("expected a transient failure, got $outcome", outcome is RefreshOutcome.Failed)
        assertEquals(STALE, store.load())
    }

    /**
     * Five requests, one dead connection: one attempt, one answer for all five. Without this each
     * queued caller would run its own exchange behind the lock, one timeout after another, and the
     * screen would hang for as long as five timeouts take instead of failing once.
     */
    @Test
    fun `shares a failed attempt with everyone who was already waiting for it`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val exchange = CountingExchange(gate) { RefreshOutcome.Failed(IOException("timeout")) }
        val coordinator = TokenRefreshCoordinator(FakeTokenStore(STALE), exchange)

        val callers = List(QUEUED) { async { coordinator.refresh(STALE.accessToken) } }
        runCurrent()
        gate.complete(Unit)
        val outcomes = callers.awaitAll()

        assertEquals(1, exchange.calls)
        assertTrue(
            "a queued caller got something other than the shared failure: $outcomes",
            outcomes.all { it is RefreshOutcome.Failed },
        )
    }

    /** The connection may be back by then, and the queued failure must not be served to it. */
    @Test
    fun `a caller arriving after a failure makes its own attempt`() = runTest {
        var answers = 0
        val exchange = CountingExchange {
            if (answers++ == 0) RefreshOutcome.Failed(IOException("timeout")) else RefreshOutcome.Refreshed(FRESH)
        }
        val store = FakeTokenStore(STALE)
        val coordinator = TokenRefreshCoordinator(store, exchange)

        val first = coordinator.refresh(STALE.accessToken)
        val second = coordinator.refresh(STALE.accessToken)

        assertTrue(first is RefreshOutcome.Failed)
        assertEquals(RefreshOutcome.Refreshed(FRESH), second)
        assertEquals(2, exchange.calls)
        assertEquals(FRESH, store.load())
    }

    @Test
    fun `does not call the server when there is nothing stored to refresh`() = runTest {
        val exchange = CountingExchange { RefreshOutcome.Refreshed(FRESH) }
        val coordinator = TokenRefreshCoordinator(FakeTokenStore(null), exchange)

        val outcome = coordinator.refresh(STALE.accessToken)

        assertEquals(RefreshOutcome.NoSession, outcome)
        assertEquals(0, exchange.calls)
    }

    /** Records what the coordinator did to it, so ordering can be asserted, not just the result. */
    private class FakeTokenStore(initial: OAuthTokens?) : TokenStore {
        private var tokens: OAuthTokens? = initial
        val journal = mutableListOf<String>()

        override suspend fun load(): OAuthTokens? {
            journal += "load"
            return tokens
        }

        override suspend fun save(tokens: OAuthTokens) {
            journal += "save"
            this.tokens = tokens
        }

        override suspend fun clear() {
            journal += "clear"
            tokens = null
        }
    }

    /**
     * Counts calls, and can be held open at [gate] so several callers are genuinely inside the
     * coordinator at once rather than merely taking turns.
     */
    private class CountingExchange(
        private val gate: CompletableDeferred<Unit>? = null,
        private val outcome: () -> RefreshOutcome,
    ) : RefreshTokenExchange {
        var calls = 0
            private set

        override suspend fun exchange(refreshToken: String): RefreshOutcome {
            calls++
            gate?.await()
            return outcome()
        }
    }

    private companion object {
        const val NOW = 1_756_000_000_000L
        val STALE = OAuthTokens("access-stale", "refresh-stale", NOW + 3_600_000L)
        val FRESH = OAuthTokens("access-fresh", "refresh-fresh", NOW + 7_200_000L)

        const val QUEUED = 5
    }
}
