package com.android.feature.achievement.ui

import com.android.feature.achievement.achievement
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementMember
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.AchievementStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

/**
 * Everything the card and the detail screen read is decided here, and every branch of it is a
 * fallback for something the server sent that this build cannot render.
 *
 * Two of those fallbacks are dishonest and pinned so they cannot drift unnoticed: [AchievementType]
 * answers an unrecognised value with `LAINNYA` and [AchievementLevel] with `KABUPATEN_KOTA` — the
 * lowest level there is, stated as fact on the card. `ParticipantType` was given an honest `UNKNOWN`
 * for exactly this reason (AND-104) and these two were not changed with it. The assertions below
 * describe what the app does today, so that adding an `UNKNOWN` member later is a deliberate edit to
 * this file rather than a silent change of what a reader is told.
 */
class AchievementUiMapperTest {

    private val defaultZone: TimeZone = TimeZone.getDefault()

    /**
     * West of Greenwich on purpose. The server stores an achievement at UTC midnight, so a formatter
     * reading it in the device's zone renders the day before — and the edit form would then save
     * that wrong day back.
     */
    @Before
    fun moveTheDeviceWestOfGreenwich() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
    }

    @After
    fun restoreTheDeviceZone() {
        TimeZone.setDefault(defaultZone)
    }

    // ---- the year on the card ----

    @Test
    fun `the card's year is the first four characters of the stored date`() {
        assertEquals("2026", card(date = "2026-08-12T00:00:00.000Z").year)
    }

    @Test
    fun `a date the server never sent leaves a dash rather than a wrong year`() {
        assertEquals("-", card(date = null).year)
        assertEquals("-", card(date = "").year)
        assertEquals("-", card(date = "   ").year)
    }

    @Test
    fun `a date too short to hold a year is a dash`() {
        assertEquals("-", card(date = "202").year)
    }

    @Test
    fun `a date that does not start with digits is a dash, not four stray characters`() {
        assertEquals("-", card(date = "12/08/2026").year)
        assertEquals("-", card(date = "kemarin").year)
    }

    // ---- the full date on the detail screen ----

    @Test
    fun `the stored date is rendered in Indonesian`() {
        assertEquals("12 Agustus 2026", detail(date = "2026-08-12T00:00:00.000Z").date)
        assertEquals("1 Januari 2026", detail(date = "2026-01-01T00:00:00.000Z").date)
    }

    /** The whole point of reading it in UTC: a UTC-midnight date must not slide to the day before. */
    @Test
    fun `a UTC-midnight date does not slip back a day on a device west of Greenwich`() {
        assertEquals("12 Agustus 2026", detail(date = "2026-08-12T00:00:00.000Z").date)
    }

    @Test
    fun `a date that will not parse falls back to its first ten characters`() {
        // Already a calendar date rather than an instant — readable enough to show as it stands.
        assertEquals("2026-05-10", detail(date = "2026-05-10").date)
        assertEquals("not-a-date", detail(date = "not-a-date-at-all").date)
    }

    @Test
    fun `no date at all is a dash on the detail screen too`() {
        assertEquals("-", detail(date = null).date)
        assertEquals("-", detail(date = "  ").date)
    }

    // ---- status ----

    @Test
    fun `the two decided statuses are recognised whatever their casing`() {
        assertEquals(AchievementStatus.APPROVED, card(status = "APPROVED").status)
        assertEquals(AchievementStatus.APPROVED, card(status = "approved").status)
        assertEquals(AchievementStatus.APPROVED, card(status = "Approved").status)
        assertEquals(AchievementStatus.REJECTED, card(status = "rejected").status)
    }

    /**
     * Pending is the fallback rather than a fourth "unknown" badge: an achievement whose status this
     * build cannot name has not been decided as far as this build knows, and "menunggu verifikasi"
     * is the one claim that is safe to make about it.
     */
    @Test
    fun `an unrecognised status and no status at all both read as pending`() {
        assertEquals(AchievementStatus.PENDING, card(status = "PENDING").status)
        assertEquals(AchievementStatus.PENDING, card(status = "NEEDS_REVISION").status)
        assertEquals(AchievementStatus.PENDING, card(status = null).status)
        assertEquals(AchievementStatus.PENDING, card(status = "").status)
    }

    // ---- the enum fallbacks ----

    @Test
    fun `an unknown achievement type decodes to Lainnya, including a missing one`() {
        assertEquals(AchievementType.LAINNYA, AchievementType.fromApiKey(null))
        assertEquals(AchievementType.LAINNYA, AchievementType.fromApiKey(""))
        assertEquals(AchievementType.LAINNYA, AchievementType.fromApiKey("ROBOTIK"))
        assertEquals(AchievementType.SAINS, AchievementType.fromApiKey("sains"))
    }

    /**
     * The costlier of the two. A level the server has since renamed is rendered "Kabupaten/Kota" —
     * the lowest level there is — on the card and on the detail screen, with nothing to say it was a
     * guess.
     */
    @Test
    fun `an unknown level decodes to the lowest one, including a missing one`() {
        assertEquals(AchievementLevel.KABUPATEN_KOTA, AchievementLevel.fromApiKey(null))
        assertEquals(AchievementLevel.KABUPATEN_KOTA, AchievementLevel.fromApiKey(""))
        assertEquals(AchievementLevel.KABUPATEN_KOTA, AchievementLevel.fromApiKey("ASEAN"))
        assertEquals(AchievementLevel.NASIONAL, AchievementLevel.fromApiKey("nasional"))
    }

    @Test
    fun `the card carries those fallbacks through unremarked`() {
        val item = card(type = "ROBOTIK", level = "ASEAN", participantType = "ALUMNI")

        assertEquals(AchievementType.LAINNYA, item.type)
        assertEquals(AchievementLevel.KABUPATEN_KOTA, item.level)
        // The one that was fixed: an unrecognised participant type stays honestly unknown.
        assertEquals(ParticipantType.UNKNOWN, item.participantType)
    }

    // ---- the plain fallbacks ----

    @Test
    fun `a nameless achievement is labelled rather than left blank`() {
        assertEquals("Tanpa Judul", card(name = null).name)
        assertEquals("Tanpa Judul", detail(name = null).name)
    }

    @Test
    fun `a missing organizer and a missing id both have somewhere to land`() {
        assertEquals("-", card(organizer = null).organizer)
        assertEquals("-", detail(organizer = null).organizer)
        assertEquals("", card(id = null).id)
        assertEquals("", detail(id = null).id)
    }

    @Test
    fun `the participant names come across in the order they were stored`() {
        val members = listOf(
            AchievementMember(id = "user-self", name = "Fauzan"),
            AchievementMember(id = "user-2", name = "Rani"),
            AchievementMember(id = "user-3", name = null)
        )

        assertEquals(listOf("Fauzan", "Rani"), card(members = members).memberNames)
        assertEquals(listOf("Fauzan", "Rani"), detail(members = members).memberNames)
    }

    // ---- rank ----

    @Test
    fun `a no-placement award is flagged as one and worded, not numbered`() {
        val data = detail(rank = 0)

        assertTrue(data.isRankNone)
        assertEquals("Tanpa peringkat", data.rankLabel)
    }

    @Test
    fun `only zero is a no-placement award`() {
        assertFalse(detail(rank = 1).isRankNone)
        assertFalse(detail(rank = null).isRankNone)
        assertFalse(detail(rank = -1).isRankNone)
        assertEquals("Juara 1", detail(rank = 1).rankLabel)
    }

    /** Nothing rendered at all beats "Juara -1": the label is null and the row is left out. */
    @Test
    fun `a rank the server should never send has no label`() {
        assertNull(detail(rank = null).rankLabel)
        assertNull(detail(rank = -1).rankLabel)
    }

    // ---- the rejection note ----

    @Test
    fun `a verifier's reason is carried onto the detail screen`() {
        assertEquals("Sertifikat buram", detail(rejectionNote = "Sertifikat buram").rejectionNote)
    }

    @Test
    fun `a blank rejection note is nothing to show`() {
        assertNull(detail(rejectionNote = "   ").rejectionNote)
        assertNull(detail(rejectionNote = null).rejectionNote)
    }

    @Test
    fun `the photo and the certificate travel to the detail screen as they are`() {
        val data = detail()

        assertEquals("https://cdn.test/foto.jpg", data.photoUrl)
        assertEquals("https://cdn.test/sertifikat.pdf", data.attachmentUrl)
    }

    // ---- helpers ----

    private fun card(
        id: String? = "ach-1",
        name: String? = "Juara 1 OSN",
        type: String? = "SAINS",
        level: String? = "PROVINSI",
        participantType: String? = "INDIVIDUAL",
        date: String? = "2026-05-10T00:00:00.000Z",
        organizer: String? = "Dinas Pendidikan Provinsi",
        members: List<AchievementMember> = listOf(AchievementMember(id = "user-self", name = "Fauzan")),
        status: String? = "PENDING"
    ) = AchievementUiMapper.toUiModel(
        achievement(
            id = id,
            name = name,
            type = type,
            level = level,
            participantType = participantType,
            date = date,
            organizer = organizer,
            members = members,
            status = status
        )
    )

    private fun detail(
        id: String? = "ach-1",
        name: String? = "Juara 1 OSN",
        date: String? = "2026-05-10T00:00:00.000Z",
        organizer: String? = "Dinas Pendidikan Provinsi",
        members: List<AchievementMember> = listOf(AchievementMember(id = "user-self", name = "Fauzan")),
        rank: Int? = 1,
        rejectionNote: String? = null
    ) = AchievementUiMapper.toDetailUiModel(
        achievement(
            id = id,
            name = name,
            date = date,
            organizer = organizer,
            members = members,
            rank = rank,
            rejectionNote = rejectionNote
        )
    )
}
