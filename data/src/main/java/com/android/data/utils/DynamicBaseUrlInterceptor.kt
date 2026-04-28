package com.android.data.utils

import com.android.domain.common.Constant
import com.android.domain.common.SchoolProvider
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class DynamicBaseUrlInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url

        val currentBaseUrl = SchoolProvider.getCurrentBaseUrl()
            ?: return chain.proceed(originalRequest)

        val newBaseUrl = currentBaseUrl.toHttpUrlOrNull()
            ?: return chain.proceed(originalRequest)

        // Only replace for API calls using the default Retrofit base URL
        // Skip if the request is already targeting the school's domain (e.g., S3 uploads)
        val defaultBaseUrl = Constant.BASE_URL.toHttpUrlOrNull()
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
