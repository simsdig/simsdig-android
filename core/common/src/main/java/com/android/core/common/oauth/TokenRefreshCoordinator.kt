package com.android.core.common.oauth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What came back from asking the server for a new access token. */
sealed interface RefreshOutcome {

    /** A new pair is stored and the caller may retry with [tokens]. */
    data class Refreshed(val tokens: OAuthTokens) : RefreshOutcome

    /** Nothing was stored to refresh. The user is signed out already. */
    data object NoSession : RefreshOutcome

    /**
     * The server rejected the refresh token itself: the session was revoked from the account
     * security menu, the account was deactivated, or the password was changed or reset. Nothing is
     * retryable and the stored tokens are gone.
     */
    data object Refused : RefreshOutcome

    /**
     * The refresh could not be completed: no network, a timeout, a 5xx. The session is still
     * believed good, so the tokens are kept and only the request that triggered this fails.
     */
    data class Failed(val cause: Throwable? = null) : RefreshOutcome
}

/**
 * Trades a refresh token for a new pair. Implemented against the school's `oauth2/token` endpoint;
 * kept as an interface so [TokenRefreshCoordinator] can be tested without a server.
 */
fun interface RefreshTokenExchange {
    suspend fun exchange(refreshToken: String): RefreshOutcome
}

/**
 * Runs one refresh at a time and shares its result with everything that queued behind it.
 *
 * **The bug this replaces.** `TokenAuthenticator` dropped the session on the first 401 outside
 * `/api/auth/`, and `ApiErrorInterceptor` did the same on `E-100003`, so no refresh could ever run:
 * an expired access token signed the user out instead of being renewed. Both now defer to this.
 *
 * **Why the lock is not enough on its own.** Serialising the callers would still send one refresh
 * per queued request, one after another, and each would rotate the refresh token again. The server
 * treats a replayed refresh token as a compromise and revokes the whole family, which signs the
 * user out of every Android device they own. So a caller that arrives holding a token which has
 * already been replaced does not refresh at all: the work was done while it waited, and it simply
 * takes the result.
 *
 * A caller passes the access token its failed request actually used. That is the comparison that
 * makes "already refreshed" detectable; passing null forces a refresh and is only correct when the
 * caller genuinely has nothing to compare.
 */
class TokenRefreshCoordinator(
    private val store: TokenStore,
    private val exchange: RefreshTokenExchange,
) {

    private val mutex = Mutex()

    suspend fun refresh(staleAccessToken: String?): RefreshOutcome = mutex.withLock {
        val stored = store.load() ?: return@withLock RefreshOutcome.NoSession

        // Refreshed by whoever held the lock before this caller. Hand back what they stored; the
        // caller retries with it and the server never sees a second rotation.
        if (staleAccessToken != null && stored.accessToken != staleAccessToken) {
            return@withLock RefreshOutcome.Refreshed(stored)
        }

        when (val outcome = exchange.exchange(stored.refreshToken)) {
            is RefreshOutcome.Refreshed -> {
                store.save(outcome.tokens)
                outcome
            }

            // The refusal is final, so the credentials go now rather than at the next launch. The
            // caller turns this into a trip back to the sign-in screen.
            RefreshOutcome.Refused -> {
                store.clear()
                outcome
            }

            // Transient. Keep the tokens: the next request, on a working connection, will get a
            // perfectly good pair out of the same refresh token.
            RefreshOutcome.NoSession,
            is RefreshOutcome.Failed,
            -> outcome
        }
    }
}
