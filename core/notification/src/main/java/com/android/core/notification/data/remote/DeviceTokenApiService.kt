package com.android.core.notification.data.remote

import com.android.core.notification.data.remote.dto.RegisterDeviceTokenRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST

/**
 * The device-token half of Core's notification API (CR-673). Both routes are session-authenticated
 * with no ability gate and are keyed on the **session**, not on the user: a caller cannot name
 * another session's token, and registering the same token from a second session steals it.
 */
interface DeviceTokenApiService {

    /** Register or rotate this session's token. 200 either way; the token is never echoed back. */
    @POST("api/notifications/devices")
    suspend fun register(@Body request: RegisterDeviceTokenRequest): Response<Unit>

    /** Unregister at logout. 204, and idempotent — deleting a row that is already gone is still 204. */
    @DELETE("api/notifications/devices")
    suspend fun unregister(): Response<Unit>
}
