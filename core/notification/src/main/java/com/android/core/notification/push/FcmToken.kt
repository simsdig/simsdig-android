package com.android.core.notification.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

private const val TAG = "FcmToken"

/**
 * This device's current FCM registration token, or null when Firebase cannot produce one — no
 * `google-services.json` client for this build, Play Services missing on the handset, or the
 * network refusing the registration call. Both flavors are registered since SG-4, so on a phone
 * with Play Services a null here is worth a look at the log.
 *
 * Null is a normal answer, not an error: every caller is best-effort and simply registers nothing.
 * Bridged by hand instead of pulling in `kotlinx-coroutines-play-services` for one `Task`.
 */
internal suspend fun currentFcmToken(): String? {
    // getInstance() throws outright when FirebaseApp never initialised, so it is guarded on its own
    // — wrapping the await as well would swallow a coroutine cancellation into a null token.
    val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrElse { error ->
        Log.w(TAG, "Firebase Messaging unavailable", error)
        return null
    }

    return suspendCancellableCoroutine { continuation ->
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
