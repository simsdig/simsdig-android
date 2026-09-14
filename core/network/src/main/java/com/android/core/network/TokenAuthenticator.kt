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
 * Renews the session when a school answers 401, and only ends it when the server says the
 * credential itself is finished (SG-4).
 *
 * **What this replaces.** Until SG-4 a 401 meant one thing: drop the session and show the login
 * screen. There was nothing to renew — the app held a session token with no way to mint another —
 * so an access token reaching its hour would have signed the user out mid-task. Now the refusal
 * starts a refresh, the request is re-sent with the new token, and the reader sees nothing at all.
 *
 * **One refresh for all of them.** OkHttp calls this once per failed call, so a screen that fires
 * five requests at once produces five 401s and five authenticators. Each hands
 * [OAuthSessionManager] the token its own request used; whoever gets the lock first refreshes, and
 * the rest are handed that result instead of rotating the refresh token again — which the server
 * reads as a replay and answers by revoking every Android session the user holds.
 *
 * **Where it stays out of the way.** Better Auth's own routes under `/api/auth/` answer 401 for
 * their own reasons, and none of them is an expired access token. And a request that has already
 * been retried once is not retried again: if the freshly minted token is refused too, the problem
 * is not the token.
 *
 * **What a 401 means to the caller, after this.** Exactly one thing: the session is over and the
 * trip back to the picker is already on its way. A refresh that merely could not be completed — no
 * network, a timeout, a 5xx at the token endpoint — is reported as the [IOException] it is, which
 * every repository already turns into "Masalah koneksi internet". Letting the 401 through instead
 * would tell the screens that raised the request that a redirect is coming when none is, and the
 * two that act on that (`EditProfileViewModel`, `DirectoryEditViewModel`) would swallow the failure
 * with no toast, no redirect and no saved profile.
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

                // The refresh token is gone: revoked from the account security menu, expired, or
                // belonging to an account that was deactivated. Nothing here is retryable.
                RefreshOutcome.Refused, RefreshOutcome.NoSession -> {
                    Log.w(TAG, "the session was refused on $path — returning to sign-in")
                    endSession()
                    null
                }

                // No network, a timeout, a 5xx at the token endpoint. The session is still believed
                // good, so only this one request fails — and it fails as a connection problem, not
                // as the 401 that started it. OkHttp lets an authenticator throw, and the exception
                // reaches the caller in place of the response.
                is RefreshOutcome.Failed -> {
                    Log.w(TAG, "could not refresh for $path, leaving the session alone", outcome.cause)
                    throw IOException("could not refresh the access token for $path", outcome.cause)
                }
            }
        }
    }

    /**
     * Drops what is cached about the signed-out user and sends the app back to the picker. The
     * tokens themselves are already gone — the coordinator clears them the moment a refresh is
     * refused.
     */
    private suspend fun endSession() {
        authPreferences.clear()
        SessionExpiredEvent.emit()
    }

    /**
     * How many times this request has been refused, this refusal included.
     *
     * Only a 401 in the chain counts. OkHttp records a followed redirect in `priorResponse` too, and
     * a request that was redirected once before its token expired has still only been refused once
     * — treating the redirect as a spent retry would leave that request's token unrenewed for good.
     */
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
