package com.android.core.notification.data.remote.dto

import com.google.gson.annotations.SerializedName

data class NotificationListResponse(
    @field:SerializedName("result") val result: List<NotificationItemDto>? = null,
    @field:SerializedName("meta") val meta: NotificationMetaDto? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
)

data class NotificationMetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("unreadCount") val unreadCount: Int? = null,
)

data class NotificationItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("body") val body: String? = null,
    @field:SerializedName("entityId") val entityId: String? = null,
    @field:SerializedName("readAt") val readAt: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
)

data class SetReadRequest(
    @field:SerializedName("read") val read: Boolean,
)
