package com.android.data.utils

import android.util.Log
import android.webkit.CookieManager
import com.android.data.source.local.datastore.AuthPreferences
import com.android.domain.common.Constant
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val authPreferences: AuthPreferences
) : Interceptor {

    companion object {
        private const val TAG = "AuthInterceptor"
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = AuthTokenProvider.getToken() ?: runBlocking {
            authPreferences.getToken()
        }

        // Get cookies from CookieManager (WebView cookies)
        val cookies = try {
            CookieManager.getInstance().getCookie(Constant.BASE_URL)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get cookies: ${e.message}")
            null
        }

        val originalRequest = chain.request()
        val isMultipart = originalRequest.body?.contentType()?.type == "multipart"

        val newRequest = originalRequest.newBuilder().apply {
            if (!token.isNullOrEmpty()) {
                header("Authorization", "Bearer $token")
                Log.d(TAG, "Bearer token added")
            }

            // Add cookies from WebView
            if (!cookies.isNullOrEmpty()) {
                header("Cookie", cookies)
            }

            // Don't add Accept header for multipart requests (let OkHttp handle it)
            if (!isMultipart) {
                header("Accept", "application/json")
            }
        }.build()

        return chain.proceed(newRequest)
    }
}