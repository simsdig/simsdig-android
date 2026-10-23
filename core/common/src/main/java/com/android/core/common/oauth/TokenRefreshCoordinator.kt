package com.android.core.common.oauth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface RefreshOutcome {

    data class Refreshed(val tokens: OAuthTokens) : RefreshOutcome

    data object NoSession : RefreshOutcome

    data object Refused : RefreshOutcome

    data class Failed(val cause: Throwable? = null) : RefreshOutcome
}

fun interface RefreshTokenExchange {
    suspend fun exchange(refreshToken: String): RefreshOutcome
}

class TokenRefreshCoordinator(
    private val store: TokenStore,
    private val exchange: RefreshTokenExchange,
) {

    private val mutex = Mutex()

    @Volatile
    private var attempts = 0L

    private var lastFailure: RefreshOutcome.Failed? = null

    suspend fun refresh(staleAccessToken: String?): RefreshOutcome {
        val seen = attempts

        return mutex.withLock {
            val stored = store.load() ?: return@withLock RefreshOutcome.NoSession

            // Refreshed by whoever held the lock before; hand back what they stored so the server never sees a second rotation.
            if (staleAccessToken != null && stored.accessToken != staleAccessToken) {
                return@withLock RefreshOutcome.Refreshed(stored)
            }

            if (attempts > seen) lastFailure?.let { return@withLock it }

            val outcome = exchange.exchange(stored.refreshToken)
            attempts++

            when (outcome) {
                is RefreshOutcome.Refreshed -> {
                    lastFailure = null
                    store.save(outcome.tokens)
                    outcome
                }

                RefreshOutcome.Refused -> {
                    lastFailure = null
                    store.clear()
                    outcome
                }

                is RefreshOutcome.Failed -> {
                    lastFailure = outcome
                    outcome
                }

                RefreshOutcome.NoSession -> {
                    lastFailure = null
                    outcome
                }
            }
        }
    }
}
