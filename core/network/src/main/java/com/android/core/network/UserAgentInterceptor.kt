package com.android.core.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Makes every native request name the app instead of the library that carries it (AND-101).
 *
 * Left alone, OkHttp's `BridgeInterceptor` fills in its own default product token (`okhttp/4.x`) on
 * any request that has no `User-Agent`. Core parses that header into the login-history audit trail
 * with the UA parser's `Bots` extension, which counts libraries as bots — so the official app was
 * recorded with no browser/OS/device and badged "Terdeteksi bot", indistinguishable from a scripted
 * client. A bare library token is also exactly what a WAF or bot filter in front of the origin is
 * entitled to challenge.
 *
 * [userAgent] leads with the app's own token and keeps OkHttp's at the end, so the transport stays
 * visible without being mistaken for the client:
 * `SIMSDIG/2.0.2 (Android 16; SM-A546E; com.simsdig.app) okhttp/4.12.0`.
 *
 * Installed as an application interceptor: the header is then already present by the time
 * `BridgeInterceptor` runs, which only sets its default when there is none.
 */
class UserAgentInterceptor(private val userAgent: String) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        // A request that already names itself keeps its own value — nothing in the app sets one
        // today, and a caller that does has a reason to.
        if (request.header(HEADER) != null) return chain.proceed(request)

        return chain.proceed(
            request.newBuilder().header(HEADER, userAgent).build()
        )
    }

    private companion object {
        const val HEADER = "User-Agent"
    }
}
