package com.android.core.notification.push

import com.android.core.notification.domain.model.PushNotificationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PushPayloadTest {

    private fun payload(
        type: String = "LETTER_APPROVED",
        entityId: String = "letter-1",
    ) = mapOf(
        PushPayload.KEY_NOTIFICATION_ID to "notif-1",
        PushPayload.KEY_TYPE to type,
        PushPayload.KEY_ENTITY_ID to entityId,
        PushPayload.KEY_TITLE to "Surat disetujui",
        PushPayload.KEY_BODY to "Pengajuan surat \"Izin\" telah disetujui.",
    )

    @Test
    fun `reads the six keys Core sends`() {
        val message = PushPayload.fromData(payload())!!

        assertEquals("notif-1", message.notificationId)
        assertEquals(PushNotificationType.LETTER_APPROVED, message.type)
        assertEquals("letter-1", message.entityId)
        assertEquals("Surat disetujui", message.title)
        assertEquals("Pengajuan surat \"Izin\" telah disetujui.", message.body)
    }

    @Test
    fun `a type this build does not know still parses, so the tap degrades instead of crashing`() {
        val message = PushPayload.fromData(payload(type = "POST_PUBLISHED"))!!

        assertEquals(PushNotificationType.UNKNOWN, message.type)
        assertEquals("letter-1", message.entityId)
    }

    @Test
    fun `a message with no entityId is not a Core push`() {
        assertNull(PushPayload.fromData(payload(entityId = "")))
        assertNull(PushPayload.fromData(payload() - PushPayload.KEY_ENTITY_ID))
    }

    @Test
    fun `a message with no type is not a Core push`() {
        assertNull(PushPayload.fromData(payload() - PushPayload.KEY_TYPE))
    }

    @Test
    fun `a message carrying only FCM's own keys is ignored`() {
        assertNull(PushPayload.fromData(mapOf("google.message_id" to "0:123", "collapse_key" to "x")))
    }

    @Test
    fun `title and body are optional, because only the tap target is load-bearing`() {
        val message = PushPayload.fromData(
            mapOf(PushPayload.KEY_TYPE to "QUIZ_GRADED", PushPayload.KEY_ENTITY_ID to "quiz-9"),
        )!!

        assertEquals("", message.title)
        assertEquals("", message.body)
        assertEquals("", message.notificationId)
    }
}
