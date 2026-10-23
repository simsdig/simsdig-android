package com.android.core.network

import android.util.Log
import com.android.core.common.AuthTokenProvider
import com.android.core.common.SessionExpiredEvent
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.oauth.TokenStore
import com.android.core.common.session.AuthPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Logs the registry code of every failed response (AND-95) and ends the session on `E-100013`.
 * `E-100003` is left to [TokenAuthenticator]: dropping the session on it would make a refresh impossible.
 * The body is only peeked, so the repository downstream still reads it in full.
 */
class ApiErrorInterceptor(
    private val authPreferences: AuthPreferences,
    private val tokenStore: TokenStore,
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

        if (envelope.forcesReLogin && !path.contains("/api/auth/")) {
            Log.w(TAG, "session-dead code ${envelope.code} on $path — clearing session")
            runBlocking {
                // Tokens go too: a deactivated account's refresh token would keep minting access tokens every route refuses.
                tokenStore.clear()
                AuthTokenProvider.setToken(null)
                authPreferences.clear()
            }
            SessionExpiredEvent.emit()
        }

        return response
    }

    private companion object {
        const val TAG = "ApiError"

        const val PEEK_BYTES = 64L * 1024L
    }
}
