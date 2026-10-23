package com.android.core.notification.push

import android.content.Intent
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType

object PushPayload {

    const val KEY_NOTIFICATION_ID = "notificationId"
    const val KEY_TYPE = "type"
    const val KEY_ENTITY_ID = "entityId"
    const val KEY_TITLE = "title"
    const val KEY_BODY = "body"

    /** Null when this is not a Core push: [KEY_TYPE] and [KEY_ENTITY_ID] are required, except that a holiday type reads a missing date as empty (SG-205). */
    fun fromData(data: Map<String, String>): PushMessage? {
        val type = data[KEY_TYPE]?.takeIf { it.isNotBlank() }?.let(PushNotificationType::from)
            ?: return null
        val entityId = data[KEY_ENTITY_ID]?.takeIf { it.isNotBlank() }
            ?: if (type.isHoliday) "" else return null
        return PushMessage(
            notificationId = data[KEY_NOTIFICATION_ID].orEmpty(),
            type = type,
            entityId = entityId,
            title = data[KEY_TITLE].orEmpty(),
            body = data[KEY_BODY].orEmpty(),
        )
    }

    /** The tapped-notification form. A launcher Intent also arrives on plain starts and recreation, so the caller must [consume] what it reads. */
    fun fromIntent(intent: Intent?): PushMessage? {
        val extras = intent?.extras ?: return null
        val data = buildMap {
            listOf(KEY_NOTIFICATION_ID, KEY_TYPE, KEY_ENTITY_ID, KEY_TITLE, KEY_BODY).forEach { key ->
                extras.getString(key)?.let { put(key, it) }
            }
        }
        return fromData(data)
    }

    fun consume(intent: Intent?) {
        intent ?: return
        intent.removeExtra(KEY_NOTIFICATION_ID)
        intent.removeExtra(KEY_TYPE)
        intent.removeExtra(KEY_ENTITY_ID)
        intent.removeExtra(KEY_TITLE)
        intent.removeExtra(KEY_BODY)
    }

    fun writeTo(intent: Intent, message: PushMessage): Intent = intent.apply {
        putExtra(KEY_NOTIFICATION_ID, message.notificationId)
        putExtra(KEY_TYPE, message.type.name)
        putExtra(KEY_ENTITY_ID, message.entityId)
        putExtra(KEY_TITLE, message.title)
        putExtra(KEY_BODY, message.body)
    }
}
