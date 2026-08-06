package com.android.core.notification.data.remote.dto

/**
 * `POST /api/notifications/devices` body. [platform] is the server's `DevicePlatform` enum and is
 * always `"ANDROID"` from this client; the server needs it to shape the platform block of the
 * outgoing FCM message and to read a delivery failure, which a token string alone cannot tell it.
 */
data class RegisterDeviceTokenRequest(
    val token: String,
    val platform: String = ANDROID,
) {
    companion object {
        const val ANDROID = "ANDROID"
    }
}
