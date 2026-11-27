package com.android.core.notification.push

import android.content.Intent
import android.os.Bundle
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.pushMessage
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The two shapes a Core push reaches the app in, and the two opposite ways it degrades.
 *
 * A message missing `type` or `entityId` is **dropped**: `CoreMessagingService` draws nothing and
 * the user never learns it arrived. A message whose `type` this build has never heard of is **not**
 * dropped — it parses to [PushNotificationType.UNKNOWN], the notification is shown, and only the
 * tap goes nowhere. Which of the two a payload lands in is decided here.
 *
 * The Intent half carries state on top of that: a launcher Intent is redelivered on every
 * configuration change, so a payload that is read but not [PushPayload.consume]d re-navigates on
 * the next recreation.
 */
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

    /**
     * An [Intent] over a plain map, which is all [PushPayload] ever asks of one: five string extras
     * that can be written, read back and removed. Robolectric would buy the same five strings for a
     * whole framework, so this stays a mockk double.
     *
     * [hasExtras] false is the ordinary app start — `Intent.getExtras()` is null there, not empty.
     */
    private fun intentWith(
        extras: MutableMap<String, String> = mutableMapOf(),
        hasExtras: Boolean = true,
    ): Intent {
        val intent = mockk<Intent>()
        if (hasExtras) {
            val bundle = mockk<Bundle>()
            every { bundle.getString(any<String>()) } answers { extras[firstArg<String>()] }
            every { intent.extras } returns bundle
        } else {
            every { intent.extras } returns null
        }
        every { intent.putExtra(any<String>(), any<String>()) } answers {
            extras[firstArg<String>()] = secondArg<String>()
            intent
        }
        every { intent.removeExtra(any<String>()) } answers {
            extras.remove(firstArg<String>())
            Unit
        }
        return intent
    }

    // ---- the data map, as a foreground delivery hands it over ----

    @Test
    fun `reads the six keys Core sends`() {
        val message = PushPayload.fromData(payload())!!

        assertEquals("notif-1", message.notificationId)
        assertEquals(PushNotificationType.LETTER_APPROVED, message.type)
        assertEquals("letter-1", message.entityId)
        assertEquals("Surat disetujui", message.title)
        assertEquals("Pengajuan surat \"Izin\" telah disetujui.", message.body)
    }

    /** SG-107 added the punch reminder to Core's catalogue; `entityId` is the person's group id. */
    @Test
    fun `the attendance punch reminder parses as itself`() {
        val message = PushPayload.fromData(payload(type = "ATTENDANCE_PUNCH_REMINDER"))!!

        assertEquals(PushNotificationType.ATTENDANCE_PUNCH_REMINDER, message.type)
    }

    /** SG-495: Core's seven disposition notices parse as themselves, so their tap is not lost as UNKNOWN. */
    @Test
    fun `the disposition types parse as themselves`() {
        listOf(
            "DISPOSITION_RECEIVED",
            "DISPOSITION_REASSIGNED",
            "DISPOSITION_DEADLINE_CHANGED",
            "DISPOSITION_OVERDUE",
            "DISPOSITION_REPLY_REQUESTED",
            "DISPOSITION_REPLY_REMINDER",
            "DISPOSITION_COMMENTED",
        ).forEach { raw ->
            val message = PushPayload.fromData(payload(type = raw))!!

            assertEquals(raw, message.type.name)
        }
    }

    @Test
    fun `a published post parses as itself, carrying the post id as entityId`() {
        val message = PushPayload.fromData(payload(type = "POST_PUBLISHED", entityId = "post-1"))!!

        assertEquals(PushNotificationType.POST_PUBLISHED, message.type)
        assertEquals("post-1", message.entityId)
    }

    /** SG-205: the three holiday types parse as themselves, and their `entityId` is a school date. */
    @Test
    fun `the three holiday types parse as themselves, carrying the date as entityId`() {
        listOf(
            "HOLIDAY_ANNOUNCED" to PushNotificationType.HOLIDAY_ANNOUNCED,
            "HOLIDAY_CHANGED" to PushNotificationType.HOLIDAY_CHANGED,
            "HOLIDAY_CANCELLED" to PushNotificationType.HOLIDAY_CANCELLED,
        ).forEach { (raw, expected) ->
            val message = PushPayload.fromData(payload(type = raw, entityId = "2026-12-25"))!!

            assertEquals(expected, message.type)
            assertEquals("2026-12-25", message.entityId)
        }
    }

    /**
     * A holiday tap still has somewhere to go without a date — Kalender on today — so a missing one
     * is read as empty instead of dropping the notification the way every other type does.
     */
    @Test
    fun `a holiday with no date is still shown, with an empty entityId`() {
        listOf("HOLIDAY_ANNOUNCED", "HOLIDAY_CHANGED", "HOLIDAY_CANCELLED").forEach { raw ->
            assertEquals("", PushPayload.fromData(payload(type = raw, entityId = ""))!!.entityId)
            assertEquals("", PushPayload.fromData(payload(type = raw, entityId = "   "))!!.entityId)
            assertEquals("", PushPayload.fromData(payload(type = raw) - PushPayload.KEY_ENTITY_ID)!!.entityId)
        }
    }

    /** The banner tap reads the holiday back off the launcher Intent, date and all. */
    @Test
    fun `a holiday survives the Intent round-trip, with or without its date`() {
        val dated = PushPayload.fromData(payload(type = "HOLIDAY_CHANGED", entityId = "2027-01-02"))!!
        val datedIntent = intentWith()
        PushPayload.writeTo(datedIntent, dated)
        assertEquals(dated, PushPayload.fromIntent(datedIntent))

        val undated = PushPayload.fromData(payload(type = "HOLIDAY_CANCELLED") - PushPayload.KEY_ENTITY_ID)!!
        val undatedIntent = intentWith()
        PushPayload.writeTo(undatedIntent, undated)
        assertEquals(undated, PushPayload.fromIntent(undatedIntent))
    }

    @Test
    fun `a type this build does not know still parses, so the tap degrades instead of crashing`() {
        val message = PushPayload.fromData(payload(type = "BRAND_NEW_TYPE"))!!

        assertEquals(PushNotificationType.UNKNOWN, message.type)
        assertEquals("letter-1", message.entityId)
    }

    /**
     * `PushNotificationType.from` is `entries.firstOrNull { it.name == raw }` — no trimming and no
     * case folding. A server that ever spells the type in its own snake_case therefore lands in the
     * shown-but-untappable branch, not in the dropped one: the notification still reaches the user.
     */
    @Test
    fun `the type match is exact, so a lower-case spelling is not the enum it looks like`() {
        val message = PushPayload.fromData(payload(type = "letter_approved"))!!

        assertEquals(PushNotificationType.UNKNOWN, message.type)
        assertEquals("letter-1", message.entityId)
        assertEquals("Surat disetujui", message.title)
    }

    @Test
    fun `a message with no entityId is not a Core push`() {
        assertNull(PushPayload.fromData(payload(entityId = "")))
        assertNull(PushPayload.fromData(payload(entityId = "   ")))
        assertNull(PushPayload.fromData(payload() - PushPayload.KEY_ENTITY_ID))
    }

    @Test
    fun `a message with no type is not a Core push`() {
        assertNull(PushPayload.fromData(payload(type = "")))
        assertNull(PushPayload.fromData(payload(type = "   ")))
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

    // ---- the launcher Intent, as a tapped notification hands it over ----

    /**
     * The in-app tap's whole path: [PushPayload.writeTo] onto the launcher Intent the PendingIntent
     * will fire, [PushPayload.fromIntent] back out of it once the Activity is up. All five keys —
     * and the same Intent object, because the presenter decorates the Intent the package manager
     * resolved rather than building one (`:core` must not name `MainActivity`).
     */
    @Test
    fun `writeTo and fromIntent round-trip every key the tap needs`() {
        val extras = mutableMapOf<String, String>()
        val intent = intentWith(extras)

        val returned = PushPayload.writeTo(intent, pushMessage())

        assertSame("writeTo decorates the resolved Intent, it does not build one", intent, returned)
        assertEquals(
            mapOf(
                PushPayload.KEY_NOTIFICATION_ID to "notif-1",
                PushPayload.KEY_TYPE to "LETTER_APPROVED",
                PushPayload.KEY_ENTITY_ID to "letter-1",
                PushPayload.KEY_TITLE to "Surat disetujui",
                PushPayload.KEY_BODY to "Pengajuan surat \"Izin\" telah disetujui.",
            ),
            extras,
        )
        assertEquals(pushMessage(), PushPayload.fromIntent(intent))
    }

    /**
     * `writeTo` stores `message.type.name`, not the string the server sent. So an unrecognised type
     * reaches the Intent as the literal `UNKNOWN`, and the server's own spelling is gone by the time
     * the tap is handled — the row is untappable on the way in *and* on the way back.
     */
    @Test
    fun `an unknown type survives the round-trip as the literal UNKNOWN`() {
        val extras = mutableMapOf<String, String>()
        val intent = intentWith(extras)
        val unrecognised = PushPayload.fromData(payload(type = "BRAND_NEW_TYPE"))!!

        PushPayload.writeTo(intent, unrecognised)

        assertEquals("UNKNOWN", extras[PushPayload.KEY_TYPE])
        assertEquals(PushNotificationType.UNKNOWN, PushPayload.fromIntent(intent)!!.type)
        assertEquals("letter-1", PushPayload.fromIntent(intent)!!.entityId)
    }

    /**
     * The reason [PushPayload.consume] exists. A launcher Intent is redelivered on every
     * configuration change, so a payload left in place navigates again on the next recreation —
     * a rotation would reopen the letter the reader has just backed out of.
     */
    @Test
    fun `consume leaves nothing for a redelivered Intent to read`() {
        val extras = mutableMapOf<String, String>()
        val intent = intentWith(extras)
        PushPayload.writeTo(intent, pushMessage())
        assertNotNull(PushPayload.fromIntent(intent))

        PushPayload.consume(intent)

        assertEquals(emptyMap<String, String>(), extras)
        assertNull(PushPayload.fromIntent(intent))
    }

    /** A cold start can hand the Activity no Intent at all; consuming nothing is not a failure. */
    @Test
    fun `consume of nothing is a no-op`() {
        PushPayload.consume(null)
    }

    @Test
    fun `a plain app start carries no payload`() {
        assertNull("no Intent at all", PushPayload.fromIntent(null))
        assertNull("an Intent with no extras", PushPayload.fromIntent(intentWith(hasExtras = false)))
        assertNull("an Intent whose extras hold nothing of ours", PushPayload.fromIntent(intentWith()))
    }

    /**
     * The Intent half is read through `fromData`, so it refuses on exactly the same rule: text with
     * nowhere to go is not a tap.
     */
    @Test
    fun `an Intent carrying only title and body is refused the way a data map is`() {
        val textOnly = mutableMapOf(
            PushPayload.KEY_TITLE to "Surat disetujui",
            PushPayload.KEY_BODY to "Pengajuan surat \"Izin\" telah disetujui.",
        )
        assertNull(PushPayload.fromIntent(intentWith(textOnly)))

        val blankType = mutableMapOf(
            PushPayload.KEY_TYPE to "   ",
            PushPayload.KEY_ENTITY_ID to "letter-1",
        )
        assertNull(PushPayload.fromIntent(intentWith(blankType)))
    }

    /** An absent extra is an absent key, not an empty string — `notificationId` may be missing. */
    @Test
    fun `an Intent with only the two required keys is still a tap`() {
        val minimal = mutableMapOf(
            PushPayload.KEY_TYPE to "EXAM_GRADED",
            PushPayload.KEY_ENTITY_ID to "attempt-3",
        )

        val message = PushPayload.fromIntent(intentWith(minimal))!!

        assertEquals(PushNotificationType.EXAM_GRADED, message.type)
        assertEquals("attempt-3", message.entityId)
        assertEquals("", message.notificationId)
        assertEquals("", message.title)
        assertEquals("", message.body)
    }
}
