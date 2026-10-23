package com.android.core.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Names the app instead of OkHttp in the User-Agent (AND-101): Core's UA parser counts library tokens as bots.
 * Installed as an application interceptor so the header is present before `BridgeInterceptor` sets its default.
 */
class UserAgentInterceptor(private val userAgent: String) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (request.header(HEADER) != null) return chain.proceed(request)

        return chain.proceed(
            request.newBuilder().header(HEADER, userAgent).build()
        )
    }

    private companion object {
        const val HEADER = "User-Agent"
    }
}
