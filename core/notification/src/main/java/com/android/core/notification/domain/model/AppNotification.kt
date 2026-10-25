package com.android.core.notification.domain.model

data class AppNotification(
    val id: String,
    val type: PushNotificationType,
    val title: String,
    val body: String,
    val entityId: String,
    val isRead: Boolean,
    /** Raw ISO-8601 instant from the server; formatted at the edge, never parsed into state. */
    val createdAt: String,
) {
    fun toPushMessage(): PushMessage = PushMessage(
        notificationId = id,
        type = type,
        entityId = entityId,
        title = title,
        body = body,
    )
}

/** [unreadCount] is the whole unread total: the server has no count route and the badge cannot be counted off loaded rows. */
data class NotificationPage(
    val items: List<AppNotification>,
    val unreadCount: Int,
)
