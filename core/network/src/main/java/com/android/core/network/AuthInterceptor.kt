package com.android.core.network

import com.android.core.common.oauth.OAuthSessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Puts the OAuth access token on every request that leaves for a school (SG-4).
 *
 * The token comes from [OAuthSessionManager] rather than from the preferences file: since SG-4 the
 * credential is an OAuth access token kept encrypted under an AndroidKeyStore key, and it is the
 * manager that knows whether the stored one is still inside its hour. Asking it here means the
 * first request after an idle night refreshes before it is sent, instead of spending a round trip
 * discovering it is expired.
 *
 * `runBlocking` on this thread is deliberate and bounded: the token is served from an in-memory
 * copy in the ordinary case, and the one case that goes to the network — an expired token — is a
 * refresh this request would otherwise have to wait for anyway, one refresh for however many
 * requests queue behind it.
 */
class AuthInterceptor(
    private val session: OAuthSessionManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking { session.accessToken() }

        val originalRequest = chain.request()
        val isMultipart = originalRequest.body?.contentType()?.type == "multipart"

        val newRequest = originalRequest.newBuilder().apply {
            if (!token.isNullOrEmpty()) {
                header("Authorization", "Bearer $token")
            }

            if (!isMultipart) {
                header("Accept", "application/json")
            }
        }.build()

        return chain.proceed(newRequest)
    }
}
