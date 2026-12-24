package com.android.feature.letter.ui

import com.android.feature.letter.WITA
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.letter
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.ui.components.DocumentSource
import com.android.feature.letter.util.DateUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.util.TimeZone

/**
 * What a letter looks like on a list card, and how forgiving the trip is.
 *
 * Every fallback here is silent: an unknown status reads as "Menunggu", an unknown type as
 * "Kustomisasi Surat", a missing subject as "Tanpa Judul", and a letter with no `createdAt` is
 * stamped with *today* rather than a dash. None of that is wrong on its own — it is the
 * combination that means a malformed record still renders as a perfectly ordinary card.
 */
class LetterUiMapperTest {

    private val systemZone: TimeZone = TimeZone.getDefault()

    @Before
    fun pinZone() = TimeZone.setDefault(WITA)

    @After
    fun restoreZone() = TimeZone.setDefault(systemZone)

    private val witaSchool: ZoneId = ZoneId.of("Asia/Makassar")

    private fun uiModel(letter: Letter, zone: ZoneId = witaSchool) = LetterUiMapper.toUiModel(letter, zone)

    @Test
    fun `a fully populated letter maps field for field`() {
        val ui = uiModel(letter())

        assertEquals("letter-1", ui.id)
        assertEquals("Permohonan Dispensasi", ui.title)
        assertEquals("Mengikuti lomba olimpiade sains tingkat provinsi", ui.description)
        assertEquals(RequestStage.SUBMITTED, ui.stage)
        assertEquals(LetterType.DISPENSATION.label, ui.typeLabel)
        assertEquals("Sri Wahyuni", ui.reviewerName)
    }

    @Test
    fun `a letter that is null everywhere still renders a complete card`() {
        val ui = uiModel(Letter())

        assertEquals("", ui.id)
        assertEquals("Tanpa Judul", ui.title)
        assertEquals("-", ui.description)
        assertEquals(RequestStage.WAITING, ui.stage)
        assertEquals(LetterType.CUSTOM.label, ui.typeLabel)
        assertNull(ui.reviewerName)
    }

    @Test
    fun `a letter with no createdAt is labelled with today rather than a dash`() {
        // `parseIsoToMillis` answers `System.currentTimeMillis()` for null, blank *and*
        // unparseable input, so nothing downstream can tell "no date" from "filed just now".
        val ui = uiModel(letter(createdAt = null))

        assertEquals(DateUtils.formatDate(System.currentTimeMillis()), ui.formattedDate)
    }

    @Test
    fun `the card's date is the UTC instant read in the device zone`() {
        // 20:00Z is already past midnight in WITA, so the list card says the 28th, as the detail
        // screen does for a school in WITA. See LetterDetailFormattersTest for that half.
        val ui = uiModel(letter(createdAt = "2026-08-27T20:00:00.000Z"))

        assertEquals("28 Agu 2026", ui.formattedDate)
    }

    // ---- the stage on the card ----

    @Test
    fun `the card carries the request stage, not the raw status`() {
        val expected = listOf(
            letter(status = "PENDING", approvalStatus = ApprovalStatus.PENDING) to RequestStage.AWAITING_APPROVAL,
            letter(status = "PENDING", approvalStatus = ApprovalStatus.APPROVED) to RequestStage.APPROVED_AWAITING_TU,
            letter(status = "PROCESS") to RequestStage.PROCESSING,
            letter(status = "REVISION") to RequestStage.RETURNED,
            letter(status = "APPROVED") to RequestStage.DONE,
            letter(status = "REJECTED") to RequestStage.REJECTED,
            letter(status = "CANCELLED") to RequestStage.CANCELLED,
            letter(status = "ESCALATED") to RequestStage.SUBMITTED,
        )
        expected.forEach { (letter, stage) -> assertEquals(stage, uiModel(letter).stage) }
    }

    @Test
    fun `a booked visit shows as a schedule line and a scheduled stage`() {
        val ui = uiModel(
            letter(
                status = "PROCESS",
                appointment = Appointment("2026-11-20", "08:00", "11:00", "Ijazah asli"),
            )
        )

        assertEquals(RequestStage.SCHEDULED, ui.stage)
        assertEquals("20 Nov, 08:00", ui.appointmentLabel)
    }

    @Test
    fun `no appointment means no schedule line`() {
        assertNull(uiModel(letter()).appointmentLabel)
    }

    @Test
    fun `the type's own name replaces the older kind's label`() {
        val ui = uiModel(letter(letterType = "CUSTOM", typeName = "Legalisir Ijazah"))

        assertEquals("Legalisir Ijazah", ui.typeLabel)
    }

    // ---- Dokumen ----

    @Test
    fun `a finished request that ends in a letter is a document without the list carrying the pdf`() {
        assertNull(uiModel(letter(status = "PROCESS")).document)
        assertNull(uiModel(letter(status = "REJECTED")).document)

        val document = uiModel(
            letter(status = "APPROVED", updatedAt = "2026-11-20T03:00:00.000Z")
        ).document!!

        assertEquals("request:letter-1", document.key)
        assertEquals(DocumentSource.REQUEST, document.source)
        assertEquals("20 Nov 2026", document.detail)
        assertNull(document.validity)
    }

    @Test
    fun `a request finished before 08 00 WITA is a document of that day, not of the day before`() {
        // 23:30Z on the 19th is 07:30 on the 20th in WITA and 06:30 in WIB, whatever zone the phone is in.
        val finished = letter(status = "APPROVED", updatedAt = "2026-11-19T23:30:00.000Z")
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))

        assertEquals("20 Nov 2026", uiModel(finished).document?.detail)
        assertEquals("20 Nov 2026", uiModel(finished, ZoneId.of("Asia/Jakarta")).document?.detail)
    }

    @Test
    fun `a shared letter is dated by the school's day next to its number`() {
        fun detail(number: String?, letterDate: String?, zone: ZoneId = witaSchool) = LetterUiMapper.toDocument(
            SharedDocument(
                id = "ol-1", subject = "Undangan", number = number, letterDate = letterDate, typeName = "Surat Undangan",
                signedFileKey = "outgoing/ol-1.pdf", validity = null, completedAt = null,
            ),
            zone,
        ).detail

        assertEquals("421/7 \u00b7 20 Nov 2026", detail("421/7", "2026-11-19T22:45:00.000Z"))
        assertEquals("20 Nov 2026", detail(null, "2026-11-19T15:00:00.000Z", ZoneId.of("Asia/Jayapura")))
        assertEquals("20 Nov 2026", detail(null, "2026-11-20"))
        assertEquals("421/7", detail("421/7", null))
    }

    @Test
    fun `a request that produces no letter is no document, a review letter is`() {
        listOf(Fulfillment.APPOINTMENT, Fulfillment.SERVICE, Fulfillment.APPROVAL).forEach {
            assertNull(it.name, uiModel(letter(status = "APPROVED", fulfillment = it)).document)
        }
        assertEquals(
            "request:letter-1",
            uiModel(letter(status = "APPROVED", fulfillment = Fulfillment.REVIEW)).document?.key,
        )
        assertEquals(
            "request:letter-1",
            uiModel(letter(status = "APPROVED", fulfillment = null)).document?.key,
        )
    }

    // ---- LetterType.fromApiKey ----

    @Test
    fun `every letter type resolves from its api key`() {
        LetterType.entries.forEach { type ->
            assertEquals(type.apiKey, type, LetterType.fromApiKey(type.apiKey))
        }
    }

    @Test
    fun `every letter type also resolves from its enum name`() {
        // Both ViewModels submit `letterType = formState.letterType?.name`, not `apiKey`. That
        // only works today because the two strings happen to match on every entry — this is the
        // assertion that fails the day someone gives one of them a different apiKey.
        LetterType.entries.forEach { type ->
            assertEquals(type.name, type, LetterType.fromApiKey(type.name))
        }
    }

    @Test
    fun `an api key resolves case-insensitively`() {
        assertEquals(LetterType.EXIT_PERMIT, LetterType.fromApiKey("exit_permit"))
    }

    @Test
    fun `a null or misspelled type falls back to CUSTOM`() {
        assertEquals(LetterType.CUSTOM, LetterType.fromApiKey(null))
        assertEquals(LetterType.CUSTOM, LetterType.fromApiKey(""))
        assertEquals(LetterType.CUSTOM, LetterType.fromApiKey("DISPENSASI"))
        assertEquals(LetterType.CUSTOM, LetterType.fromApiKey("EXIT-PERMIT"))
    }

    @Test
    fun `an unknown type reads as Kustomisasi Surat on the card when it has no type name`() {
        val ui = uiModel(letter(letterType = "SURAT_SAKTI"))

        assertEquals("Kustomisasi Surat", ui.typeLabel)
    }
}
