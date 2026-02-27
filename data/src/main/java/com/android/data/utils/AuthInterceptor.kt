package com.android.data.utils

import android.util.Log
import android.webkit.CookieManager
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor : Interceptor {

    companion object {
        private const val TAG = "AuthInterceptor"
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = AuthTokenProvider.getToken()

        val originalRequest = chain.request()
        val isMultipart = originalRequest.body?.contentType()?.type == "multipart"
        val baseUrl = originalRequest.url.scheme + "://" + originalRequest.url.host

        val cookies = try {
            CookieManager.getInstance().getCookie(baseUrl)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get cookies: ${e.message}")
            null
        }

        val newRequest = originalRequest.newBuilder().apply {
            if (!token.isNullOrEmpty()) {
                header("Authorization", "Bearer $token")
            }

            if (!cookies.isNullOrEmpty()) {
                header("Cookie", cookies)
            }

            if (!isMultipart) {
                header("Accept", "application/json")
            }
        }.build()

        return chain.proceed(newRequest)
    }
}