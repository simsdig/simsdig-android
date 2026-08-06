package com.android.core.notification.domain.model

/**
 * One Core push, as it arrives in the FCM message's `data` block — the whole client contract
 * (CR-673). `title`/`body` are mirrored into `data` by the server precisely so a data-only
 * delivery still has text to render, which is why this model reads them from there and never from
 * the `notification` block.
 *
 * `createdAt` also travels in the payload but nothing on Android reads it: the notification is
 * drawn the moment it arrives and the tap resolves off [type] + [entityId] alone.
 */
data class PushMessage(
    val notificationId: String,
    val type: PushNotificationType,
    val entityId: String,
    val title: String,
    val body: String,
)
