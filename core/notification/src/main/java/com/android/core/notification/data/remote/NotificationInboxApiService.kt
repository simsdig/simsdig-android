package com.android.core.notification.data.remote

import com.android.core.notification.data.remote.dto.NotificationListResponse
import com.android.core.notification.data.remote.dto.SetReadRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface NotificationInboxApiService {

    @GET("api/notifications")
    suspend fun getNotifications(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("unread") unread: Boolean? = null,
    ): Response<NotificationListResponse>

    @POST("api/notifications/{notificationId}/read")
    suspend fun setRead(
        @Path("notificationId") notificationId: String,
        @Body request: SetReadRequest,
    ): Response<Unit>

    @POST("api/notifications/read-all")
    suspend fun setAllRead(@Body request: SetReadRequest): Response<Unit>

    @DELETE("api/notifications/{notificationId}")
    suspend fun delete(@Path("notificationId") notificationId: String): Response<Unit>

    @DELETE("api/notifications")
    suspend fun deleteAll(): Response<Unit>
}
