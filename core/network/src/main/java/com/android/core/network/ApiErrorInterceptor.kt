package com.android.core.network

import android.util.Log
import com.android.core.common.AuthTokenProvider
import com.android.core.common.SessionExpiredEvent
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.session.AuthPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Reads the registry code off every failed response, for the two things a code is for (AND-95).
 *
 * **Triage.** The code and the path are logged together, so a user's "it just says an error"
 * becomes one searchable line. Doing it here rather than in each repository means a surface that
 * forgot to log — or that never had its own error mapper — is covered anyway.
 *
 * **Session death.** `E-100003` (unauthenticated) and `E-100013` (account deactivated) mean there
 * is nothing to retry and nothing the reader can do on the screen they are on, so the session is
 * dropped and the app returns to login. [TokenAuthenticator] already does this for a 401, but it
 * can only ever see a 401: Core states the status is transport metadata that may be normalised
 * later, so the reaction is pinned to the code as the issue requires, not to the status.
 *
 * The body is only peeked, so the repository downstream still reads it in full.
 */
class ApiErrorInterceptor(
    private val authPreferences: AuthPreferences,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.isSuccessful) return response

        val path = response.request.url.encodedPath
        val body = runCatching { response.peekBody(PEEK_BYTES).string() }.getOrNull()
        val envelope = ApiErrorEnvelope.parse(body)

        Log.w(
            TAG,
            "${response.request.method} $path -> ${response.code} " +
                "code=${envelope.code ?: "-"} message=${envelope.primary?.message ?: envelope.message ?: "-"}",
        )

        // Auth endpoints answer their own domain failures (wrong password, unlinked Google account)
        // and are excluded for the same reason TokenAuthenticator excludes them: signing the user
        // out mid-login helps nobody.
        if (envelope.forcesReLogin && !path.contains("/api/auth/")) {
            Log.w(TAG, "session-dead code ${envelope.code} on $path — clearing session")
            runBlocking {
                AuthTokenProvider.setToken(null)
                authPreferences.clear()
            }
            SessionExpiredEvent.emit()
        }

        return response
    }

    private companion object {
        const val TAG = "ApiError"

        /** Enough for the envelope; an error body larger than this is not one we can read anyway. */
        const val PEEK_BYTES = 64L * 1024L
    }
}
