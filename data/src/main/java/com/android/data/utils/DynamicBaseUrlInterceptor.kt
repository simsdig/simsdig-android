package com.android.data.utils

import com.android.data.BuildConfig
import com.android.domain.common.SchoolProvider
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class DynamicBaseUrlInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url

        if (BuildConfig.IS_DEVELOPMENT) return chain.proceed(originalRequest)

        val currentBaseUrl = SchoolProvider.getCurrentBaseUrl()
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
}
