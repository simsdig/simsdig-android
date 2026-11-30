package com.android.core.notification.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PushNotificationTypeTest {

    private val letterTypes = listOf(
        "OUTGOING_LETTER_REVIEW_REQUESTED",
        "OUTGOING_LETTER_RETURNED",
        "OUTGOING_LETTER_APPROVAL_REQUESTED",
        "OUTGOING_LETTER_APPROVED",
        "OUTGOING_LETTER_REJECTED",
        "OUTGOING_LETTER_COMPLETED",
        "OUTGOING_LETTER_SHARED",
        "OUTGOING_LETTER_CANCELLED",
        "LETTER_APPROVAL_REQUESTED",
        "LETTER_REQUEST_APPROVED",
        "LETTER_SCHEDULED",
        "LETTER_FILED_ON_BEHALF",
        "LETTER_CLOSED",
        "LETTER_ATTENDANCE_EXCUSED",
        "LETTER_EARLY_LEAVE_APPROVED",
    )

    @Test
    fun `the outgoing letter and request approval types are read from their wire names`() {
        letterTypes.forEach { raw ->
            val type = PushNotificationType.from(raw)
            assertEquals(raw, type.name)
            assertFalse(raw, type == PushNotificationType.UNKNOWN)
        }
    }

    @Test
    fun `a type this build does not know, or none, is UNKNOWN`() {
        assertEquals(PushNotificationType.UNKNOWN, PushNotificationType.from("OUTGOING_LETTER_TELEPORTED"))
        assertEquals(PushNotificationType.UNKNOWN, PushNotificationType.from(null))
    }
}
