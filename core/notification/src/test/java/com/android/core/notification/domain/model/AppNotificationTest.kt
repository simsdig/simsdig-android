package com.android.core.notification.domain.model

import com.android.core.notification.appNotification
import com.android.core.notification.pushData
import com.android.core.notification.push.PushPayload
import com.android.core.notification.pushMessage
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * One tap table, two entry points.
 *
 * A row opened from the bell and a push opened from the system tray both resolve through
 * `PushRouteResolver`, which switches on [PushNotificationType] and [PushMessage.entityId] alone.
 * [AppNotification.toPushMessage] is what keeps that honest: the two entry points must hand the
 * resolver the *same* [PushMessage] for the same event, or the same notification opens two
 * different screens depending on where it was tapped.
 *
 * Route resolution itself is not this module's job — it lives in `:app` and is pinned by
 * `PushRouteResolverTest` — so what is asserted here is the equality, not the destination.
 */
class AppNotificationTest {

    @Test
    fun `the inbox row and the push resolve to the very same message`() {
        val row = appNotification()

        assertEquals(PushPayload.fromData(pushData()), row.toPushMessage())
    }

    /**
     * The one field that is renamed on the way across: the inbox calls it `id`, the push calls it
     * `notificationId`. Everything else keeps its name and its value.
     */
    @Test
    fun `id becomes notificationId and nothing else moves`() {
        val message = appNotification(
            id = "notif-9",
            type = PushNotificationType.EXAM_GRADED,
            title = "Nilai ujian keluar",
            body = "Nilai Ujian Tengah Semester sudah dapat dilihat.",
            entityId = "attempt-3",
            isRead = true,
            createdAt = "2026-08-27T01:00:00.000Z",
        ).toPushMessage()

        assertEquals("notif-9", message.notificationId)
        assertEquals(PushNotificationType.EXAM_GRADED, message.type)
        assertEquals("Nilai ujian keluar", message.title)
        assertEquals("Nilai Ujian Tengah Semester sudah dapat dilihat.", message.body)
        assertEquals("attempt-3", message.entityId)
    }

    /**
     * `isRead` and `createdAt` are inbox state, not tap state — the resolver has no use for either,
     * so a read row and an unread one tap to exactly the same place.
     */
    @Test
    fun `whether the row was read makes no difference to where it goes`() {
        assertEquals(
            appNotification(isRead = false).toPushMessage(),
            appNotification(isRead = true, createdAt = "2020-01-01T00:00:00.000Z").toPushMessage(),
        )
    }

    /**
     * A type this build does not know reaches the resolver as `UNKNOWN` from both directions, so the
     * degradation is the same either way: the row is shown, and only the tap goes nowhere.
     */
    @Test
    fun `a type this build does not know degrades identically on both paths`() {
        val row = appNotification(type = PushNotificationType.UNKNOWN)
        val push = PushPayload.fromData(pushData(type = "POST_PUBLISHED"))!!

        assertEquals(push, row.toPushMessage())
        assertEquals(PushNotificationType.UNKNOWN, row.toPushMessage().type)
    }

    /** A page carries the caller's whole unread total, because the badge cannot be counted off it. */
    @Test
    fun `a page holds its rows and the total the badge renders`() {
        val page = NotificationPage(items = listOf(appNotification()), unreadCount = 41)

        assertEquals(listOf("notif-1"), page.items.map { it.id })
        assertEquals(41, page.unreadCount)
        assertEquals(
            "the total is the caller's, not the page's — one row here, forty-one unread overall",
            1,
            page.items.size,
        )
    }

    /** The fixture and the push helper describe the same event; if they drift, so do the tests. */
    @Test
    fun `the shared fixtures agree with each other`() {
        assertEquals(pushMessage(), PushPayload.fromData(pushData()))
        assertEquals(pushMessage(), appNotification().toPushMessage())
    }
}
