package com.android.core.notification.domain.model

/**
 * One row of the notification inbox (the bell), as opposed to [PushMessage], which is the same
 * event as it arrives over FCM.
 *
 * [toPushMessage] is what keeps the two taps honest: a row opened from the bell and a push opened
 * from the system tray both go through `PushRouteResolver`, so there is exactly one table mapping a
 * [PushNotificationType] to a screen and no chance of the two drifting apart.
 */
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

/**
 * A page of the inbox plus the caller's whole unread total.
 *
 * [unreadCount] rides along with every page because the server has no separate count route and the
 * badge cannot be counted off the loaded rows.
 */
data class NotificationPage(
    val items: List<AppNotification>,
    val unreadCount: Int,
)
