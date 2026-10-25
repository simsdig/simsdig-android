package com.android.core.notification.domain.repository

/** Both calls answer a plain [Boolean]: push is the optional surface, so a failure is logged and dropped, never surfaced. */
interface DeviceTokenRepository {

    suspend fun register(token: String): Boolean

    suspend fun unregister(): Boolean
}
