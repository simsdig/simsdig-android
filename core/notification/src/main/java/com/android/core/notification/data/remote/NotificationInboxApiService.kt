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

/**
 * The inbox half of Core's notification API, next to [DeviceTokenApiService]'s device half.
 *
 * No ability gate on any of these: every row already names its recipient, so the server scopes the
 * query to the caller instead of checking a permission. Nothing here may be called for another user.
 */
interface NotificationInboxApiService {

    /**
     * Newest first (`createdAt desc, id desc`). `meta.unreadCount` is the caller's whole unread
     * total, not the page's — it is what the bell badge renders.
     */
    @GET("api/notifications")
    suspend fun getNotifications(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("unread") unread: Boolean? = null,
    ): Response<NotificationListResponse>

    /** Marks one row read or unread. 404 when the id is gone or belongs to someone else. */
    @POST("api/notifications/{notificationId}/read")
    suspend fun setRead(
        @Path("notificationId") notificationId: String,
        @Body request: SetReadRequest,
    ): Response<Unit>

    /** Same, for the caller's whole inbox at once. */
    @POST("api/notifications/read-all")
    suspend fun setAllRead(@Body request: SetReadRequest): Response<Unit>

    /** Removes one row for good. 404 when it is already gone or belongs to someone else. */
    @DELETE("api/notifications/{notificationId}")
    suspend fun delete(@Path("notificationId") notificationId: String): Response<Unit>

    /**
     * Empties the caller's inbox. Not a 404 on an already-empty one — the caller asked for an empty
     * inbox, and an empty inbox is what they get.
     */
    @DELETE("api/notifications")
    suspend fun deleteAll(): Response<Unit>
}
