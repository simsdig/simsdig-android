package com.android.core.network

import com.android.core.common.SchoolProvider
import com.android.core.common.session.AuthPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Rewrites the placeholder host in [BuildConfig.BASE_URL] to the host of the school this session
 * belongs to.
 *
 * [SchoolProvider] is in-memory only, and both places that fill it — the splash screen and school
 * selection — are skippable: Navigation Compose restores its own back stack after a process death,
 * so a user coming back to an app Android killed lands straight on the screen they left and the
 * splash never runs. An empty provider used to mean "leave the request alone", which in production
 * sends it to the `http://localhost/` placeholder — a connection failure reported as "Masalah
 * Koneksi Internet" while the session is perfectly valid, and the reason a restored app could not
 * load the attendance config (leaving the punch button dead) or replay a queued punch from
 * WorkManager, which starts its own process and never sees the splash at all.
 *
 * So fall back to the same disk copy the URL was saved to at login, exactly as [AuthInterceptor]
 * does for the token, and re-seed the provider from it so every later request (and the UI reading
 * it directly) is served from memory again.
 *
 * The rewrite runs in both flavors. Development used to return early here, which pinned it to the
 * staging host its [BuildConfig.BASE_URL] names and made the school picker's second entry — a Core
 * server on the LAN — unreachable. Picking staging there still rewrites staging to staging, so the
 * behaviour that flavor had is unchanged.
 */
class DynamicBaseUrlInterceptor(
    private val authPreferences: AuthPreferences
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url

        val currentBaseUrl = currentBaseUrl()
            ?: return chain.proceed(originalRequest)

        val newBaseUrl = currentBaseUrl.toHttpUrlOrNull()
            ?: return chain.proceed(originalRequest)

        val defaultBaseUrl = BuildConfig.BASE_URL.toHttpUrlOrNull()
            ?: return chain.proceed(originalRequest)

        if (originalUrl.host != defaultBaseUrl.host) {
            return chain.proceed(originalRequest)
        }

        val newUrl = originalUrl.newBuilder()
            .scheme(newBaseUrl.scheme)
            .host(newBaseUrl.host)
            .port(newBaseUrl.port)
            .build()

        val newRequest = originalRequest.newBuilder()
            .url(newUrl)
            .build()

        return chain.proceed(newRequest)
    }

    /** In-memory first, then the disk copy written at login — which outlives the process. */
    private fun currentBaseUrl(): String? {
        SchoolProvider.getCurrentBaseUrl()?.takeIf { it.isNotBlank() }?.let { return it }

        return runBlocking {
            authPreferences.getBaseUrl()?.takeIf { it.isNotBlank() }?.also { savedBaseUrl ->
                SchoolProvider.setCurrentBaseUrl(savedBaseUrl)
            }
        }
    }
}
