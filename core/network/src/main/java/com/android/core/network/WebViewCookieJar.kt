package com.android.core.network

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Bridges WebView's CookieManager with OkHttp's CookieJar.
 * Enables OkHttp to send cookies set by WebView (e.g., after Better Auth login)
 * and store cookies received from API responses back into WebView's CookieManager.
 */
class WebViewCookieJar : CookieJar {

    private val cookieManager: CookieManager by lazy {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val urlString = url.toString()
        cookies.forEach { cookie ->
            cookieManager.setCookie(urlString, cookie.toString())
        }
        cookieManager.flush()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val urlString = url.toString()
        val cookieString = cookieManager.getCookie(urlString) ?: return emptyList()

        return cookieString.split(";")
            .mapNotNull { cookiePart ->
                Cookie.parse(url, cookiePart.trim())
            }
    }
}
