package com.android.core.notification.data.repository

import android.util.Log
import com.android.core.notification.data.remote.DeviceTokenApiService
import com.android.core.notification.data.remote.dto.RegisterDeviceTokenRequest
import com.android.core.notification.domain.repository.DeviceTokenRepository

class DeviceTokenRepositoryImpl(
    private val apiService: DeviceTokenApiService,
) : DeviceTokenRepository {

    override suspend fun register(token: String): Boolean = runCatching {
        val response = apiService.register(RegisterDeviceTokenRequest(token = token))
        if (!response.isSuccessful) {
            Log.w(TAG, "Register device token failed: HTTP ${response.code()}")
        }
        response.isSuccessful
    }.getOrElse { error ->
        // Every caller is best-effort: an offline logout or a Firebase outage must not take the
        // sign-out (or the sign-in) down with it.
        Log.w(TAG, "Register device token failed", error)
        false
    }

    override suspend fun unregister(): Boolean = runCatching {
        val response = apiService.unregister()
        if (!response.isSuccessful) {
            Log.w(TAG, "Unregister device token failed: HTTP ${response.code()}")
        }
        response.isSuccessful
    }.getOrElse { error ->
        Log.w(TAG, "Unregister device token failed", error)
        false
    }

    private companion object {
        const val TAG = "DeviceTokenRepository"
    }
}
