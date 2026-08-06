package com.android.core.notification.domain.repository

/**
 * The backend half of the token lifecycle.
 *
 * Both calls answer a plain [Boolean] rather than a `Resource`, because neither has a screen: push
 * is the optional surface and the in-app data is the durable one, so a failure here is logged and
 * dropped, never surfaced. Nothing in the app branches on the result — it exists so the caller can
 * log the outcome.
 */
interface DeviceTokenRepository {

    suspend fun register(token: String): Boolean

    suspend fun unregister(): Boolean
}
