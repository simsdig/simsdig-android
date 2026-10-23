package com.android.core.network

import com.android.core.common.oauth.OAuthSessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Puts the OAuth access token on every request that leaves for a school (SG-4).
 * `runBlocking` is deliberate: the token is served from memory, and an expired one means a refresh this request would wait for anyway.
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
