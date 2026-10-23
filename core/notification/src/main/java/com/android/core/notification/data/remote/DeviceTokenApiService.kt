package com.android.core.notification.data.remote

import com.android.core.notification.data.remote.dto.RegisterDeviceTokenRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST

/** Core's device-token routes (CR-673), keyed on the session, not the user: registering the same token from a second session steals it. */
interface DeviceTokenApiService {

    @POST("api/notifications/devices")
    suspend fun register(@Body request: RegisterDeviceTokenRequest): Response<Unit>

    @DELETE("api/notifications/devices")
    suspend fun unregister(): Response<Unit>
}
