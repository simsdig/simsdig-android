package com.android.coreapp.ui.components

import android.graphics.Bitmap
import android.util.Log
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.net.toUri

private const val TAG = "LoginWebView"
private const val DEEP_LINK_SCHEME = "coreapp"
private const val SESSION_TOKEN_COOKIE = "core.session_token"
private const val SESSION_DATA_COOKIE = "core.session_data"

/**
 * WebView Composable untuk login dengan:
 * 1. Deep link detection (coreapp://login/success)
 * 2. Dashboard redirect interception (fallback)
 * 3. Cookie extraction (core.session_token, core.session_data)
 * 4. JavaScript Interface untuk komunikasi website -> native
 */
@Composable
fun LoginWebView(
    url: String,
    modifier: Modifier = Modifier,
    onSessionTokenReceived: (sessionToken: String, sessionData: String?) -> Unit = { _, _ -> },
    onPageStarted: ((url: String) -> Unit)? = null,
    onPageFinished: ((url: String) -> Unit)? = null,
    onError: ((error: String) -> Unit)? = null,
    javascriptEnabled: Boolean = true,
) {
    var webView: WebView? by remember { mutableStateOf(null) }
    var hasExtractedToken by remember { mutableStateOf(false) }

    val baseUrl = remember(url) {
        url.toUri().let {
            "${it.scheme}://${it.host}${if (it.port != -1) ":${it.port}" else ""}"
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
                    settings.apply {
                        javaScriptEnabled = javascriptEnabled
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                        mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    }

                    webViewClient = object : WebViewClient() {

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            Log.d(TAG, "=== onPageStarted ===")
                            Log.d(TAG, "URL: $url")
                            url?.let { onPageStarted?.invoke(it) }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            Log.d(TAG, "=== onPageFinished ===")
                            Log.d(TAG, "URL: $url")
                            url?.let { currentUrl ->
                                onPageFinished?.invoke(currentUrl)

                                view?.evaluateJavascript("""
                                    (function() {
                                        // Override pushState untuk detect deep link navigation
                                        var originalPushState = history.pushState;
                                        history.pushState = function(state, title, url) {
                                            if (url && url.startsWith('coreapp://')) {
                                                console.log('Deep link detected via pushState: ' + url);
                                                window.Android.onLoginSuccess();
                                                return;
                                            }
                                            return originalPushState.apply(history, arguments);
                                        };
                                        
                                        // Listen for beforeunload jika website pakai window.location
                                        window.addEventListener('beforeunload', function(e) {
                                            var target = window.location.href;
                                            if (target && target.startsWith('coreapp://')) {
                                                window.Android.onLoginSuccess();
                                            }
                                        });
                                        
                                        console.log('Deep link interceptor installed');
                                    })();
                                """.trimIndent(), null)
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            val errorMessage = error?.description?.toString() ?: "Unknown error"
                            Log.e(TAG, "WebView Error: $errorMessage")
                            onError?.invoke(errorMessage)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val requestUrl = request?.url?.toString() ?: return false
                            val requestUri = request.url
                            val scheme = requestUri?.scheme ?: ""
                            val path = requestUri?.path ?: ""

                            Log.d(TAG, "=== shouldOverrideUrlLoading ===")
                            Log.d(TAG, "URL: $requestUrl")
                            Log.d(TAG, "Scheme: $scheme, Path: $path")
                            Log.d(TAG, "hasExtractedToken: $hasExtractedToken")

                            // ============================================
                            // PRIORITY 1: Intercept Deep Link dari Website
                            // Format: coreapp://login/success
                            // ============================================
                            if (scheme == DEEP_LINK_SCHEME) {
                                Log.d(TAG, ">>> DEEP LINK DETECTED! Scheme: $scheme")
                                Log.d(TAG, ">>> Full URL: $requestUrl")

                                if (!hasExtractedToken) {
                                    hasExtractedToken = true
                                    Log.d(TAG, ">>> Extracting cookies from base URL: $baseUrl")
                                    extractSessionCookies(baseUrl, onSessionTokenReceived)
                                }

                                return true
                            }

                            // ============================================
                            // PRIORITY 2: Intercept Dashboard Redirect
                            // Fallback jika deep link tidak ter-trigger
                            // ============================================
                            if (path.startsWith("/dashboard") && !hasExtractedToken) {
                                Log.d(TAG, ">>> FALLBACK: Dashboard redirect detected!")
                                Log.d(TAG, ">>> Blocking dashboard and extracting cookies...")

                                hasExtractedToken = true
                                extractSessionCookies(baseUrl, onSessionTokenReceived)

                                return true
                            }

                            return false
                        }
                    }

                    // ============================================
                    // JavaScript Interface
                    // Website bisa call: Android.onLoginSuccess()
                    // ============================================
                    addJavascriptInterface(
                        WebAppInterface(
                            baseUrl = baseUrl,
                            onLoginSuccess = {
                                if (!hasExtractedToken) {
                                    hasExtractedToken = true
                                    extractSessionCookies(baseUrl, onSessionTokenReceived)
                                }
                            }
                        ),
                        "Android"
                    )

                    loadUrl(url)
                    webView = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * JavaScript Interface untuk komunikasi website -> native Android
 *
 * Di website, panggil:
 * - window.Android.onLoginSuccess() - saat login berhasil
 * - window.Android.onLoginFailed(message) - saat login gagal
 */
class WebAppInterface(
    private val baseUrl: String,
    private val onLoginSuccess: () -> Unit,
    private val onLoginFailed: ((String) -> Unit)? = null
) {
    @android.webkit.JavascriptInterface
    fun onLoginSuccess() {
        Log.d(TAG, ">>> JS Interface: onLoginSuccess() called!")
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            onLoginSuccess.invoke()
        }
    }

    @android.webkit.JavascriptInterface
    fun onLoginFailed(message: String) {
        Log.d(TAG, ">>> JS Interface: onLoginFailed() called with message: $message")
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            onLoginFailed?.invoke(message)
        }
    }
}

/**
 * Extract session cookies from CookieManager
 * Looks for core.session_token and core.session_data
 */
private fun extractSessionCookies(
    url: String,
    onSessionTokenReceived: (sessionToken: String, sessionData: String?) -> Unit,
) {
    val cookieManager = CookieManager.getInstance()
    val cookiesString = cookieManager.getCookie(url)

    Log.d(TAG, "=== extractSessionCookies ===")
    Log.d(TAG, "URL: $url")
    Log.d(TAG, "Raw cookies: $cookiesString")

    if (cookiesString.isNullOrEmpty()) {
        Log.w(TAG, ">>> No cookies available for URL: $url")
        return
    }

    // Parse cookies ke Map
    val cookieMap = cookiesString.split(";")
        .mapNotNull { cookie ->
            val parts = cookie.trim().split("=", limit = 2)
            if (parts.size == 2) {
                val key = parts[0].trim()
                val value = parts[1].trim()
                Log.d(TAG, "Cookie: $key = ${value.take(30)}...")
                key to value
            } else null
        }
        .toMap()

    val sessionToken = cookieMap[SESSION_TOKEN_COOKIE]
    val sessionData = cookieMap[SESSION_DATA_COOKIE]

    Log.d(TAG, "Session Token found: ${sessionToken?.take(20)}...")
    Log.d(TAG, "Session Data found: ${sessionData?.take(20)}...")

    if (!sessionToken.isNullOrEmpty()) {
        Log.d(TAG, ">>> SUCCESS! Token extracted, calling callback...")

        // Pastikan callback dijalankan di Main Thread
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            onSessionTokenReceived(sessionToken, sessionData)
        }
    } else {
        Log.w(TAG, ">>> FAILED! No session token found in cookies")
    }
}

/**
 * Clear session cookies untuk logout
 */
fun clearSessionCookies(baseUrl: String) {
    val cookieManager = CookieManager.getInstance()

    Log.d(TAG, "=== clearSessionCookies ===")
    Log.d(TAG, "Clearing cookies for: $baseUrl")

    cookieManager.setCookie(baseUrl, "$SESSION_TOKEN_COOKIE=; Max-Age=0; Path=/")
    cookieManager.setCookie(baseUrl, "$SESSION_DATA_COOKIE=; Max-Age=0; Path=/")
    cookieManager.flush()

    Log.d(TAG, ">>> Cookies cleared successfully")
}
