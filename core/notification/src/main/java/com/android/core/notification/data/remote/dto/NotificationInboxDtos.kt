package com.android.core.notification.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * `GET api/notifications` envelope. Unlike most list responses in this app the `meta` block is
 * read: `unreadCount` is the only source of the badge, and it cannot be derived from the loaded
 * page (with the default limit the only unread rows may sit past the end of it).
 */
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

/**
 * One inbox row. Deliberately the same five fields the push payload carries plus `readAt`, so a row
 * tapped here resolves to a screen through the very same path a tapped push does.
 */
data class NotificationItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("body") val body: String? = null,
    @field:SerializedName("entityId") val entityId: String? = null,
    @field:SerializedName("readAt") val readAt: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
)

/** Body of both read routes. `false` un-reads, which is why this is a flag and not an empty POST. */
data class SetReadRequest(
    @field:SerializedName("read") val read: Boolean,
)
