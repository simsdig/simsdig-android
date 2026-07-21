package com.android.core.network

import com.android.core.common.SchoolProvider
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds an `Origin` (and matching `Referer`) header to authenticated Better Auth `api/auth`
 * requests that carry the session cookie.
 *
 * Better Auth's origin-check middleware rejects a cookie-bearing `api/auth` request that has no
 * `Origin` with `403 MISSING_OR_NULL_ORIGIN`. Native OkHttp requests never set an `Origin`, so a
 * cookie-authenticated change-password call needs one supplied explicitly. The value is the current
 * school host — the app's own web origin, which the backend trusts.
 *
 * Source of truth for the host is [SchoolProvider.getCurrentBaseUrl] (the same value
 * [DynamicBaseUrlInterceptor] rewrites the request host to). Falls back to the outgoing request's
 * own host when [SchoolProvider] is empty (e.g. the development flavor, which skips host rewriting).
 * Place this AFTER [DynamicBaseUrlInterceptor] so the fallback reads the already-rewritten host.
 */
class OriginHeaderInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        val origin = SchoolProvider.getCurrentBaseUrl()
            ?.toHttpUrlOrNull()
            ?.let { "${it.scheme}://${it.host}" }
            ?: request.url.let { "${it.scheme}://${it.host}" }

        val newRequest = request.newBuilder()
            .header("Origin", origin)
            .header("Referer", "$origin/")
            .build()

        return chain.proceed(newRequest)
    }
}
