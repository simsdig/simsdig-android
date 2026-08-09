package com.android.feature.auth.ui.components

import android.graphics.Bitmap
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.core.common.AppUserAgent

private const val TAG = "LoginWebView"
private const val DEEP_LINK_SCHEME = "coreapp"
private const val DEEP_LINK_HOST = "auth"
private const val DEEP_LINK_PATH = "/callback"
private const val SESSION_COOKIE_NAME = "core.session_token"

@Composable
fun LoginWebView(
    url: String,
    modifier: Modifier = Modifier,
    onTokenReceived: (token: String) -> Unit = {},
    onWebViewCreated: (() -> Unit)? = null,
    onPageStarted: ((url: String) -> Unit)? = null,
    onPageFinished: ((url: String) -> Unit)? = null,
    onError: ((error: String) -> Unit)? = null,
) {
    var webView: WebView? by remember { mutableStateOf(null) }
    var hasExtractedToken by remember { mutableStateOf(false) }
    var hasInjectedLoginStyle by remember(url) { mutableStateOf(false) }

    // Derive the host that the WebView is allowed to navigate within.
    // Any navigation to a different host should still stay inside the WebView
    // (not leak to an external browser) — we just let it load normally.
    val allowedHost = remember(url) {
        try {
            android.net.Uri.parse(url).host
        } catch (e: Exception) {
            null
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webView?.onResume()
                Lifecycle.Event.ON_PAUSE -> webView?.onPause()
                Lifecycle.Event.ON_DESTROY -> {
                    webView?.destroy()
                    webView = null
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webView?.destroy()
            webView = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    onWebViewCreated?.invoke()
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                        mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        // AND-101: append the app's own token to the WebView's Chrome UA rather than
                        // replacing it, so the backend still parses browser/OS/device as it always
                        // has — and a WebView login and a native login by the same person are
                        // recognisably one client in login history instead of two.
                        userAgentString = "$userAgentString ${AppUserAgent.token(context)}"
                    }

                    webViewClient = object : WebViewClient() {

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            url?.let { onPageStarted?.invoke(it) }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            url?.let { currentUrl ->
                                onPageFinished?.invoke(currentUrl)

                                if (!hasInjectedLoginStyle && currentUrl.contains("/login")) {
                                    hasInjectedLoginStyle = true
                                    view?.evaluateJavascript("""
                                        (function() {
                                            var style = document.createElement('style');
                                            style.innerHTML = 'body { display: flex; flex-direction: column; justify-content: center; align-items: center; min-height: 100vh; margin: 0; padding: 0; box-sizing: border-box; } form { width: 100%; }';
                                            document.head.appendChild(style);
                                        })();
                                    """.trimIndent(), null)
                                }

                                // FIX #3 — Fallback cookie check on page load.
                                // In production the server may redirect to the dashboard via an HTTP
                                // 302 that the WebView follows internally without ever triggering
                                // shouldOverrideUrlLoading. We therefore also try to extract the
                                // session cookie once each page finishes loading.
                                if (!hasExtractedToken && !currentUrl.contains("/login")) {
                                    val cookies = CookieManager.getInstance().getCookie(currentUrl)
                                    val token = extractSessionToken(cookies)
                                    if (!token.isNullOrEmpty()) {
                                        hasExtractedToken = true
                                        Log.d(TAG, "Token extracted from session cookie in onPageFinished (production fallback)")
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            onTokenReceived(token)
                                        }
                                    }
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            onError?.invoke(error?.description?.toString() ?: "Unknown error")
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val requestUri = request?.url ?: return false
                            val scheme = requestUri.scheme ?: return false

                            // Primary: intercept deep link callback (coreapp://auth/callback)
                            if (scheme == DEEP_LINK_SCHEME
                                && requestUri.host == DEEP_LINK_HOST
                                && requestUri.path == DEEP_LINK_PATH
                            ) {
                                val token = requestUri.getQueryParameter("token")
                                if (!token.isNullOrEmpty() && !hasExtractedToken) {
                                    hasExtractedToken = true
                                    Log.d(TAG, "Token received via deep link callback")
                                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                                        onTokenReceived(token)
                                    }
                                } else if (token.isNullOrEmpty()) {
                                    Log.w(TAG, "Deep link callback received without token")
                                    onError?.invoke("Login callback received without token")
                                }
                                return true
                            }

                            // FIX #1 — Keep ALL http/https navigation inside the WebView.
                            // Previously returning false here caused Android to hand off https://
                            // redirects to the system browser in production. We must return true
                            // only when we want to block the load, and let the WebView handle
                            // every http/https URL itself.
                            if (scheme == "https" || scheme == "http") {
                                val urlStr = requestUri.toString()

                                // Fallback cookie extraction on redirect away from the login page.
                                if (!hasExtractedToken && !urlStr.contains("/login")) {
                                    val cookies = CookieManager.getInstance().getCookie(urlStr)
                                    val token = extractSessionToken(cookies)
                                    if (!token.isNullOrEmpty()) {
                                        hasExtractedToken = true
                                        Log.d(TAG, "Token extracted from session cookie (shouldOverrideUrlLoading fallback)")
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            onTokenReceived(token)
                                        }
                                        // Block the navigation — we have the token; no need to load the dashboard.
                                        return true
                                    }
                                }

                                // No token yet — let the WebView continue loading the URL itself
                                // instead of handing it off to an external browser.
                                return false
                            }

                            // Block any other unknown scheme (tel:, intent:, market:, etc.)
                            // to prevent leaking to external apps.
                            Log.w(TAG, "Blocked navigation to unknown scheme: $scheme")
                            return true
                        }
                    }

                    loadUrl(url)
                    webView = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun extractSessionToken(cookies: String?): String? {
    if (cookies.isNullOrEmpty()) return null
    return cookies.split(";")
        .map { it.trim() }
        .firstOrNull {
            val name = it.substringBefore("=")
            // Production HTTPS often sets Better Auth's cookie with a secure-cookie
            // prefix (__Secure-/__Host-), which staging/dev over plain http does not.
            name == SESSION_COOKIE_NAME ||
                name == "__Secure-$SESSION_COOKIE_NAME" ||
                name == "__Host-$SESSION_COOKIE_NAME"
        }
        ?.substringAfter("=")
        // FIX #2 — Do NOT blindly strip after the first dot.
        // The raw cookie value is the full signed token produced by Better Auth.
        // For the WebView/cookie path the server stores the plain session ID (no dot),
        // but if the value does contain a dot the HMAC suffix starts after the LAST dot,
        // not the first.  Use the full value so the backend can verify it.
        ?.takeIf { it.isNotEmpty() }
}
