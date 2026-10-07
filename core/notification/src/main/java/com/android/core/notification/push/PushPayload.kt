package com.android.core.notification.push

import android.content.Intent
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType

/**
 * Reads a [PushMessage] out of the two shapes FCM hands it to us in: the `data` map when the
 * message lands while the app is in the foreground, and the launcher Intent's extras when the SDK
 * drew the notification itself and the user tapped it.
 *
 * Both carry the same six string keys — FCM rejects non-string data values, so nothing here parses
 * a number or an object.
 */
object PushPayload {

    const val KEY_NOTIFICATION_ID = "notificationId"
    const val KEY_TYPE = "type"
    const val KEY_ENTITY_ID = "entityId"
    const val KEY_TITLE = "title"
    const val KEY_BODY = "body"

    /**
     * Null when this is not a Core push. Both [KEY_TYPE] and [KEY_ENTITY_ID] are required: the
     * tap has nowhere to go without them, and every message Core sends carries both.
     *
     * The one exception is a holiday type ([PushNotificationType.isHoliday]): its `entityId` is a
     * date, and a tap without one still opens Kalender on today, so a missing date is read as an
     * empty one rather than dropping the notification (SG-205).
     */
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

    /**
     * The tapped-notification form. A launcher Intent also arrives on a plain app start and on every
     * configuration change, so the caller must [consume] what it reads — otherwise the same tap
     * re-navigates on the next recreation.
     */
    fun fromIntent(intent: Intent?): PushMessage? {
        val extras = intent?.extras ?: return null
        val data = buildMap {
            listOf(KEY_NOTIFICATION_ID, KEY_TYPE, KEY_ENTITY_ID, KEY_TITLE, KEY_BODY).forEach { key ->
                extras.getString(key)?.let { put(key, it) }
            }
        }
        return fromData(data)
    }

    /** Strips the payload so a re-delivered Intent is no longer read as a fresh tap. */
    fun consume(intent: Intent?) {
        intent ?: return
        intent.removeExtra(KEY_NOTIFICATION_ID)
        intent.removeExtra(KEY_TYPE)
        intent.removeExtra(KEY_ENTITY_ID)
        intent.removeExtra(KEY_TITLE)
        intent.removeExtra(KEY_BODY)
    }

    /** Copies the payload onto the Intent the in-app notification's tap will launch. */
    fun writeTo(intent: Intent, message: PushMessage): Intent = intent.apply {
        putExtra(KEY_NOTIFICATION_ID, message.notificationId)
        putExtra(KEY_TYPE, message.type.name)
        putExtra(KEY_ENTITY_ID, message.entityId)
        putExtra(KEY_TITLE, message.title)
        putExtra(KEY_BODY, message.body)
    }
}
