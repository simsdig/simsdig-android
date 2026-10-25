package com.android.core.notification.data.remote.dto

data class RegisterDeviceTokenRequest(
    val token: String,
    val platform: String = ANDROID,
) {
    companion object {
        const val ANDROID = "ANDROID"
    }
}
