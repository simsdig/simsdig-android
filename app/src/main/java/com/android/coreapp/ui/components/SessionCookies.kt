package com.android.coreapp.ui.components

import android.webkit.CookieManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Clears WebView session cookies on logout/session-expiry so the login WebView doesn't silently
 * resume a stale session on next load. Mirrored in feature/profile's ProfileNavGraph for the same
 * reason (that module can't depend on :app); keep both in sync if this changes.
 */
suspend fun clearSessionCookies() {
    withTimeoutOrNull(3000) {
        suspendCancellableCoroutine { continuation ->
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
