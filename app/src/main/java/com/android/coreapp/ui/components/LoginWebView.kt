package com.android.coreapp.ui.components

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
import kotlin.coroutines.resume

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

                            // Primary: intercept deep link callback
                            if (requestUri.scheme == DEEP_LINK_SCHEME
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

                            // Fallback: detect redirect away from login (e.g., to dashboard)
                            // when server fails to redirect via deep link
                            val urlStr = requestUri.toString()
                            if (!hasExtractedToken && !urlStr.contains("/login")) {
                                val cookies = CookieManager.getInstance().getCookie(urlStr)
                                val token = extractSessionToken(cookies)
                                if (!token.isNullOrEmpty()) {
                                    hasExtractedToken = true
                                    Log.d(TAG, "Token extracted from session cookie (fallback)")
                                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                                        onTokenReceived(token)
                                    }
                                    return true
                                }
                            }

                            return false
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

suspend fun clearSessionCookies() {
    kotlinx.coroutines.withTimeoutOrNull(3000) {
        kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies {
                cookieManager.flush()
                if (continuation.isActive) {
                    continuation.resume(Unit)
                }
            }
        }
    }
}

private fun extractSessionToken(cookies: String?): String? {
    if (cookies.isNullOrEmpty()) return null
    return cookies.split(";")
        .map { it.trim() }
        .firstOrNull { it.startsWith("$SESSION_COOKIE_NAME=") }
        ?.substringAfter("=")
        ?.substringBefore(".") // Cookie is signed: <token>.<hmac_signature>
        ?.takeIf { it.isNotEmpty() }
}
