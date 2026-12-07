package com.android.core.notification.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

private const val TAG = "FcmToken"

/** This device's FCM token, or null when Firebase cannot produce one. Null is a normal answer: callers are best-effort. */
internal suspend fun currentFcmToken(): String? {
    // getInstance() throws when FirebaseApp never initialised; guard it alone so awaiting cannot swallow a cancellation into null.
    val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrElse { error ->
        Log.w(TAG, "Firebase Messaging unavailable", error)
        return null
    }

    return suspendCancellableCoroutine { continuation ->
        // Kept over its replacement register(): Core sends to this FCM token and cannot target the installation ID that
        // register() yields (SG-637). Never set firebase_messaging_installation_id_enabled: with it on, getToken() throws.
        @Suppress("DEPRECATION")
        messaging.token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                continuation.resume(task.result)
            } else {
                Log.w(TAG, "FCM token unavailable", task.exception)
                continuation.resume(null)
            }
        }
    }
}
