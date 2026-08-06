package com.android.core.notification.push

import android.util.Log
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.SessionRepository
import com.android.core.notification.domain.repository.DeviceTokenRepository

/**
 * The one place the device token is handed to, or taken back from, Core.
 *
 * Deliberately does **not** call `FirebaseMessaging.deleteToken()` on sign-out. Registration is a
 * delete-then-create on both the token and the session, so the next person to sign in on this
 * handset takes the same token by construction; dropping it would only make that login wait for a
 * freshly minted one.
 */
class FcmPushTokenLifecycle(
    private val sessionRepository: SessionRepository,
    private val deviceTokenRepository: DeviceTokenRepository,
) : PushTokenLifecycle {

    override suspend fun onSignedIn() {
        // Reads the token from disk rather than AuthTokenProvider: this also runs from the
        // messaging service, whose process can start without any screen having restored it.
        if (sessionRepository.getToken().isNullOrBlank()) {
            Log.d(TAG, "No session, skipping device token registration")
            return
        }
        val fcmToken = currentFcmToken() ?: return
        val registered = deviceTokenRepository.register(fcmToken)
        Log.d(TAG, "Device token registered: $registered")
    }

    override suspend fun onSignedOut() {
        val unregistered = deviceTokenRepository.unregister()
        Log.d(TAG, "Device token unregistered: $unregistered")
    }

    private companion object {
        const val TAG = "PushTokenLifecycle"
    }
}
