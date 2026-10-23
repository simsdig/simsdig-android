package com.android.core.notification.push

import android.util.Log
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.SessionRepository
import com.android.core.notification.domain.repository.DeviceTokenRepository

class FcmPushTokenLifecycle(
    private val sessionRepository: SessionRepository,
    private val deviceTokenRepository: DeviceTokenRepository,
) : PushTokenLifecycle {

    override suspend fun onSignedIn() {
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
