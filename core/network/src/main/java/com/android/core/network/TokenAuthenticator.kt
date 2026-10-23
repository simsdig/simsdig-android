package com.android.core.network

import android.util.Log
import com.android.core.common.SessionExpiredEvent
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.oauth.RefreshOutcome
import com.android.core.common.session.AuthPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.io.IOException

/**
 * Renews the session on a 401 and ends it only when the server refuses the credential itself (SG-4).
 * OkHttp calls this once per failed call: every concurrent 401 hands [OAuthSessionManager] the token its request used,
 * and the lock makes one of them refresh. A second rotation reads as a replay and revokes every session.
 * `/api/auth/` routes and an already-retried request are skipped. A refresh that merely could not complete is thrown as
 * [IOException], not passed on as a 401, so screens do not wait for a redirect that is not coming.
 */
class TokenAuthenticator(
    private val session: OAuthSessionManager,
    private val authPreferences: AuthPreferences,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val path = response.request.url.encodedPath
        if (path.contains("/api/auth/")) {
            Log.d(TAG, "401 on auth endpoint ($path) — letting the caller handle it")
            return null
        }

        if (attemptCount(response) > 1) {
            Log.w(TAG, "401 again after a refresh on $path — giving up")
            return null
        }

        val stale = response.request.header("Authorization")
            ?.removePrefix(BEARER)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        return runBlocking {
            when (val outcome = session.refreshAfterUnauthorized(stale)) {
                is RefreshOutcome.Refreshed ->
                    response.request.newBuilder()
                        .header("Authorization", BEARER + outcome.tokens.accessToken)
                        .build()

                RefreshOutcome.Refused, RefreshOutcome.NoSession -> {
                    Log.w(TAG, "the session was refused on $path — returning to sign-in")
                    endSession()
                    null
                }

                is RefreshOutcome.Failed -> {
                    Log.w(TAG, "could not refresh for $path, leaving the session alone", outcome.cause)
                    throw IOException("could not refresh the access token for $path", outcome.cause)
                }
            }
        }
    }

    private suspend fun endSession() {
        authPreferences.clear()
        SessionExpiredEvent.emit()
    }

    private fun attemptCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            if (prior.code == HTTP_UNAUTHORIZED) count++
            prior = prior.priorResponse
        }
        return count
    }

    private companion object {
        const val TAG = "TokenAuthenticator"
        const val BEARER = "Bearer "
        const val HTTP_UNAUTHORIZED = 401
    }
}
