package com.android.core.network

import com.android.core.common.SchoolProvider
import com.android.core.common.session.AuthPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Rewrites the placeholder host in [BuildConfig.BASE_URL] to the host of the selected school.
 * [SchoolProvider] is memory-only and empty after process death (restored back stack, WorkManager), so fall back
 * to the disk copy saved at login and re-seed the provider. Runs in both flavors.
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

    private fun currentBaseUrl(): String? {
        SchoolProvider.getCurrentBaseUrl()?.takeIf { it.isNotBlank() }?.let { return it }

        return runBlocking {
            authPreferences.getBaseUrl()?.takeIf { it.isNotBlank() }?.also { savedBaseUrl ->
                SchoolProvider.setCurrentBaseUrl(savedBaseUrl)
            }
        }
    }
}
