package com.android.core.common.oauth

import android.util.Log
import com.android.core.common.AuthTokenProvider
import com.android.core.common.Resource

/**
 * The one place the rest of the app asks about the OAuth session (SG-4).
 *
 * It owns three things that were previously spread across the ViewModels and the interceptors: what
 * the current access token is, what to do when the server refuses it, and what a sign-out has to
 * hand back. Everything above it — the sign-in screen, the splash, the sign-out — states an
 * intention and reads an outcome; nothing else touches [TokenStore] or the token endpoint.
 *
 * [AuthTokenProvider] is kept in step with the access token on every change. It is no longer what
 * authenticates a request — [com.android.core.network.AuthInterceptor] reads this manager — but it
 * is still the value [com.android.core.common.cache.SessionScopedCache] keys on, so a cache entry
 * cannot survive into another user's session. A refresh changes it too, which evicts the caches
 * once an hour; refilling a cache costs a request, whereas a cache that outlived a session leaks
 * the previous user's data.
 */
class OAuthSessionManager(
    private val tokenStore: TokenStore,
    private val refreshCoordinator: TokenRefreshCoordinator,
    private val repository: OAuthRepository,
    /** The school the stored tokens belong to. Read at the moment of use, never captured. */
    private val currentBaseUrl: suspend () -> String?,
    /** Records the school a new pair belongs to. [signIn] calls it before the pair is stored. */
    private val saveBaseUrl: suspend (String) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) {

    /**
     * The token to send, refreshing first when the stored one has expired.
     *
     * Refreshing here rather than waiting for the 401 saves a round trip on the first request after
     * an hour idle, which is the request the user is watching a spinner for. The 401 path stays
     * because a token can also be revoked while it is still inside its hour.
     *
     * A refresh that could not be completed hands back the expired token deliberately: the server
     * is the authority on whether it is really finished, and a request that fails with 401 goes
     * down the retry path instead of the user being signed out over a dropped connection.
     */
    suspend fun accessToken(): String? {
        val stored = tokenStore.load() ?: return null.also { AuthTokenProvider.setToken(null) }

        if (!stored.isExpired(now())) {
            AuthTokenProvider.setToken(stored.accessToken)
            return stored.accessToken
        }

        return when (val outcome = refresh(stored.accessToken)) {
            is RefreshOutcome.Refreshed -> outcome.tokens.accessToken
            RefreshOutcome.Refused, RefreshOutcome.NoSession -> null
            is RefreshOutcome.Failed -> stored.accessToken
        }
    }

    /**
     * Renews the session after a request came back 401, for the token that request actually used.
     *
     * Passing that token is what lets the coordinator tell "my token is stale" from "the session is
     * gone": a request that queued behind someone else's refresh is handed the new pair instead of
     * rotating the refresh token a second time — which the server reads as a replay and answers by
     * revoking every Android session the user has.
     */
    suspend fun refreshAfterUnauthorized(staleAccessToken: String?): RefreshOutcome =
        refresh(staleAccessToken)

    /**
     * Exchanges the code the browser returned and stores the pair it buys.
     *
     * The three writes are ordered so that a process killed between any two of them never leaves a
     * pair next to a school it does not belong to: whatever pair is left is dropped, then the school
     * is recorded, and only then the new pair. Storing the pair first would let a relaunch send this
     * school's tokens to the one signed into before it.
     */
    suspend fun signIn(baseUrl: String, code: String, codeVerifier: String): Resource<Unit> {
        return when (val exchanged = repository.exchangeCode(baseUrl, code, codeVerifier)) {
            is Resource.Success -> {
                val tokens = exchanged.data ?: return Resource.Error(EXCHANGE_FAILED)
                tokenStore.clear()
                saveBaseUrl(baseUrl)
                tokenStore.save(tokens)
                AuthTokenProvider.setToken(tokens.accessToken)
                Resource.Success(Unit)
            }

            else -> Resource.Error(exchanged.message ?: EXCHANGE_FAILED)
        }
    }

    /**
     * Hands the refresh token back and forgets the session.
     *
     * The revocation is what ends the app's session row on the server, so the device stops being
     * listed under Keamanan and the refresh token cannot be used again. It is attempted first and
     * never allowed to fail the sign-out: the credentials are dropped from this device whatever the
     * network did, because the alternative is a user held on a screen they asked to leave.
     */
    suspend fun signOut() {
        val stored = tokenStore.load()
        val baseUrl = runCatching { currentBaseUrl() }.getOrNull()

        if (stored != null && !baseUrl.isNullOrBlank()) {
            runCatching { repository.revoke(baseUrl, stored.refreshToken) }
                .onFailure { Log.w(TAG, "sign-out could not reach the revocation endpoint", it) }
        }

        tokenStore.clear()
        AuthTokenProvider.setToken(null)
    }

    private suspend fun refresh(staleAccessToken: String?): RefreshOutcome {
        val outcome = refreshCoordinator.refresh(staleAccessToken)

        when (outcome) {
            is RefreshOutcome.Refreshed -> AuthTokenProvider.setToken(outcome.tokens.accessToken)
            // The coordinator has already dropped the stored pair; this is the in-memory copy that
            // the caches key on going with it.
            RefreshOutcome.Refused, RefreshOutcome.NoSession -> AuthTokenProvider.setToken(null)
            is RefreshOutcome.Failed -> Unit
        }

        return outcome
    }

    private companion object {
        const val TAG = "OAuthSession"
        const val EXCHANGE_FAILED = "Gagal menyelesaikan proses masuk"
    }
}
