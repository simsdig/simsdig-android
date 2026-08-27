package com.android.feature.letter.ui

import com.android.feature.letter.WITA
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.letter
import com.android.feature.letter.ui.components.LetterStatus
import com.android.feature.letter.util.DateUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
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

    @Test
    fun `a fully populated letter maps field for field`() {
        val ui = LetterUiMapper.toUiModel(letter())

        assertEquals("letter-1", ui.id)
        assertEquals("Permohonan Dispensasi", ui.title)
        assertEquals("Mengikuti lomba olimpiade sains tingkat provinsi", ui.description)
        assertEquals(LetterStatus.PENDING, ui.status)
        assertEquals(LetterType.DISPENSATION, ui.letterType)
        assertEquals("Sri Wahyuni", ui.reviewerName)
    }

    @Test
    fun `a letter that is null everywhere still renders a complete card`() {
        val ui = LetterUiMapper.toUiModel(Letter())

        assertEquals("", ui.id)
        assertEquals("Tanpa Judul", ui.title)
        assertEquals("-", ui.description)
        assertEquals(LetterStatus.PENDING, ui.status)
        assertEquals(LetterType.CUSTOM, ui.letterType)
        assertNull(ui.reviewerName)
    }

    @Test
    fun `a letter with no createdAt is labelled with today rather than a dash`() {
        // `parseIsoToMillis` answers `System.currentTimeMillis()` for null, blank *and*
        // unparseable input, so nothing downstream can tell "no date" from "filed just now".
        val ui = LetterUiMapper.toUiModel(letter(createdAt = null))

        assertEquals(DateUtils.formatDate(System.currentTimeMillis()), ui.formattedDate)
    }

    @Test
    fun `the card's date is the UTC instant read in the device zone`() {
        // 20:00Z is already past midnight in WITA, so the list card says the 28th — while the
        // detail screen, which treats the trailing Z as a literal, says the 27th for the same
        // string. See LetterDetailFormattersTest for the other half of that disagreement.
        val ui = LetterUiMapper.toUiModel(letter(createdAt = "2026-08-27T20:00:00.000Z"))

        assertEquals("28 Agu 2026", ui.formattedDate)
    }

    // ---- mapStatus, the list-card copy ----

    @Test
    fun `every status the server sends has a badge`() {
        val expected = mapOf(
            "PENDING" to LetterStatus.PENDING,
            "PROCESS" to LetterStatus.PROCESS,
            "APPROVED" to LetterStatus.APPROVED,
            "REJECTED" to LetterStatus.REJECTED,
            "REVISION" to LetterStatus.REVISION,
            "CANCELLED" to LetterStatus.CANCELLED,
        )

        expected.forEach { (raw, status) ->
            assertEquals(raw, status, LetterUiMapper.toUiModel(letter(status = raw)).status)
        }
    }

    @Test
    fun `status matching ignores case`() {
        assertEquals(
            LetterStatus.APPROVED,
            LetterUiMapper.toUiModel(letter(status = "approved")).status
        )
    }

    @Test
    fun `an unknown status falls back to Menunggu rather than failing`() {
        // A status added server-side after this build shipped renders as PENDING — the letter is
        // still readable, but the badge silently understates where it actually is.
        assertEquals(
            LetterStatus.PENDING,
            LetterUiMapper.toUiModel(letter(status = "ESCALATED")).status
        )
        assertEquals(LetterStatus.PENDING, LetterUiMapper.toUiModel(letter(status = null)).status)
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
    fun `an unknown type reads as Kustomisasi Surat on the card`() {
        val ui = LetterUiMapper.toUiModel(letter(letterType = "SURAT_SAKTI"))

        assertEquals(LetterType.CUSTOM, ui.letterType)
        assertEquals("Kustomisasi Surat", ui.letterType.label)
    }
}
