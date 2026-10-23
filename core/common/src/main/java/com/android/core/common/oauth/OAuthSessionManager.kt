package com.android.core.common.oauth

import android.util.Log
import com.android.core.common.AuthTokenProvider
import com.android.core.common.Resource

/**
 * The one place the app asks about the OAuth session (SG-4); nothing else touches [TokenStore] or the token endpoint.
 * [AuthTokenProvider] is kept in step with the access token because [SessionScopedCache] keys on it: a cache must not outlive a session.
 */
class OAuthSessionManager(
    private val tokenStore: TokenStore,
    private val refreshCoordinator: TokenRefreshCoordinator,
    private val repository: OAuthRepository,
    /** The school the stored tokens belong to. Read at the moment of use, never captured. */
    private val currentBaseUrl: suspend () -> String?,
    private val saveBaseUrl: suspend (String) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) {

    /**
     * The token to send, refreshing first when expired. A refresh that could not complete returns the expired token:
     * the 401 retry path then decides, and a dropped connection does not sign the user out.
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

    suspend fun refreshAfterUnauthorized(staleAccessToken: String?): RefreshOutcome =
        refresh(staleAccessToken)

    /** Write order matters: drop the old pair, record the school, then store the new pair, so a kill between steps never leaves a pair next to the wrong school. */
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

    /** Revokes first, which ends the server-side session row, but never lets a failure block the local sign-out. */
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
