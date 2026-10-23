package com.android.core.notification.domain.model

/** One Core push as it arrives in the FCM `data` block (CR-673). `title`/`body` are read from `data`, never from the `notification` block. */
data class PushMessage(
    val notificationId: String,
    val type: PushNotificationType,
    val entityId: String,
    val title: String,
    val body: String,
)
