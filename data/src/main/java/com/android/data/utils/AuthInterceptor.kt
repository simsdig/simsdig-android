package com.android.data.utils

import com.android.data.source.local.datastore.AuthPreferences
import com.android.domain.common.AuthTokenProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val authPreferences: AuthPreferences
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        // Try in-memory first, fall back to disk (survives process kill)
        val token = AuthTokenProvider.getToken() ?: runBlocking {
            authPreferences.getToken()?.also { diskToken ->
                AuthTokenProvider.setToken(diskToken)
            }
        }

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
