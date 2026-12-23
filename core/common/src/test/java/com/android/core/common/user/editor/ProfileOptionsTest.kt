package com.android.core.common.user.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The option tables are an API contract, and this one has already been broken twice.
 *
 * #AND-98: the editor offered `CAR`, `SHUTTLE`, `PARENTS`, `GUARDIAN` and `BOARDING` while Core's
 * `ResidenceType`/`TransportationMode` want `PRIVATE_CAR`, `SCHOOL_BUS`, `WITH_PARENTS`,
 * `WITH_GUARDIAN` and `BOARDING_HOUSE`, so every save carrying one was rejected by validation with
 * nothing on screen to explain it. #AND-112 was the same defect on `rank`, and
 * [ProfileRankOptionsTest] has guarded that table since; nothing guarded these.
 *
 * The expectations below are Core's enums transcribed in order, not the app's own list re-read: a
 * value the server would refuse must never reach the picker, and a key the server accepts must
 * never be missing from it.
 */
class ProfileOptionsTest {

    /** Core's `ResidenceType`, in schema order. */
    private val serverResidenceTypes = listOf(
        "WITH_PARENTS",
        "WITH_GUARDIAN",
        "BOARDING_HOUSE",
        "DORMITORY",
        "ORPHANAGE",
        "ISLAMIC_BOARDING",
        "OTHER",
    )

    /** Core's `TransportationMode`, in schema order. */
    private val serverTransportationModes = listOf(
        "WALKING",
        "PUBLIC_TRANSPORT",
        "SCHOOL_BUS",
        "TRAIN",
        "MOTORCYCLE_TAXI",
        "TRADITIONAL_TRANSPORT",
        "BOAT",
        "HORSE",
        "BICYCLE",
        "MOTORCYCLE",
        "PRIVATE_CAR",
        "OTHER",
    )

    /** Core's `Religion`, in schema order. */
    private val serverReligions = listOf(
        "ISLAM",
        "CHRISTIAN",
        "CATHOLIC",
        "HINDU",
        "BUDDHIST",
        "CONFUCIAN",
        "OTHERS",
    )

    /** Core's `SpecialNeed` in schema order, each with the name the web shows for it (`SPECIAL_NEED_LABELS`). */
    private val serverSpecialNeeds = listOf(
        "VISUAL_IMPAIRMENT" to "Tunanetra (Gangguan Penglihatan)",
        "HEARING_IMPAIRMENT" to "Tunarungu (Gangguan Pendengaran)",
        "MILD_INTELLECTUAL" to "Tunagrahita Ringan (Intelektual di Bawah Rata-rata)",
        "MODERATE_INTELLECTUAL" to "Tunagrahita Sedang (Intelektual Jauh di Bawah Rata-rata)",
        "MILD_PHYSICAL" to "Tunadaksa Ringan (Gangguan Fisik Ringan)",
        "BEHAVIORAL" to "Tunalaras (Gangguan Emosi dan Perilaku)",
        "SPEECH_IMPAIRMENT" to "Tunawicara (Gangguan Bicara)",
        "HYPERACTIVE" to "Hiperaktif",
        "GIFTED_INTELLIGENCE" to "Cerdas Istimewa",
        "GIFTED_TALENT" to "Bakat Istimewa",
        "LEARNING_DIFFICULTY" to "Kesulitan Belajar",
        "SUBSTANCE_ABUSE" to "Narkoba",
        "INDIGO" to "Indigo (Persepsi dan Intuisi di Luar Kebiasaan)",
        "DOWN_SYNDROME" to "Down Syndrome",
        "AUTISM" to "Autis",
    )

    @Test
    fun `specialNeeds is the server enum with the names of the web`() {
        assertEquals(serverSpecialNeeds, ProfileOptions.specialNeeds.map { it.value to it.label })
    }

    @Test
    fun `residenceType is the server enum, no invented value and none missing`() {
        assertEquals(serverResidenceTypes, ProfileOptions.residenceType.map { it.value })
    }

    @Test
    fun `transportationMode is the server enum, no invented value and none missing`() {
        assertEquals(serverTransportationModes, ProfileOptions.transportationMode.map { it.value })
    }

    @Test
    fun `religion is the server enum, no invented value and none missing`() {
        assertEquals(serverReligions, ProfileOptions.religion.map { it.value })
    }

    /**
     * The five keys #AND-98 was actually about, named one by one so a regression says which one it
     * reintroduced rather than only that a list changed.
     */
    @Test
    fun `the five keys AND-98 renamed are gone and their replacements are offered`() {
        val residence = ProfileOptions.residenceType.map { it.value }
        val transport = ProfileOptions.transportationMode.map { it.value }

        assertTrue("PARENTS was renamed WITH_PARENTS", "PARENTS" !in residence)
        assertTrue("GUARDIAN was renamed WITH_GUARDIAN", "GUARDIAN" !in residence)
        assertTrue("BOARDING was renamed BOARDING_HOUSE", "BOARDING" !in residence)
        assertTrue("CAR was renamed PRIVATE_CAR", "CAR" !in transport)
        assertTrue("SHUTTLE was renamed SCHOOL_BUS", "SHUTTLE" !in transport)

        assertTrue("WITH_PARENTS" in residence)
        assertTrue("WITH_GUARDIAN" in residence)
        assertTrue("BOARDING_HOUSE" in residence)
        assertTrue("PRIVATE_CAR" in transport)
        assertTrue("SCHOOL_BUS" in transport)
    }

    /**
     * "Lainnya" is `OTHER` on the two student columns and `OTHERS` on religion. The plural is not a
     * typo — it is what Core stores — so a tidy-up that unified them would reintroduce #AND-98 on a
     * third column.
     */
    @Test
    fun `the Lainnya key is singular on the student columns and plural on religion`() {
        assertEquals("OTHER", ProfileOptions.residenceType.last().value)
        assertEquals("OTHER", ProfileOptions.transportationMode.last().value)
        assertEquals("OTHERS", ProfileOptions.religion.last().value)
    }

    @Test
    fun `every option carries a label, and no key is offered twice`() {
        listOf(
            "residenceType" to ProfileOptions.residenceType,
            "transportationMode" to ProfileOptions.transportationMode,
            "religion" to ProfileOptions.religion,
            "specialNeeds" to ProfileOptions.specialNeeds,
        ).forEach { (name, options) ->
            assertTrue("$name has a blank label", options.all { it.label.isNotBlank() })
            assertEquals("$name has a duplicate key", options.size, options.map { it.value }.toSet().size)
        }
    }

    @Test
    fun `a stored key reads back as its Indonesian label`() {
        assertEquals("Mobil Pribadi", ProfileOptions.labelFor(ProfileOptions.transportationMode, "PRIVATE_CAR"))
        assertEquals("Antar Jemput (Bus Sekolah)", ProfileOptions.labelFor(ProfileOptions.transportationMode, "SCHOOL_BUS"))
        assertEquals("Bersama Orang Tua", ProfileOptions.labelFor(ProfileOptions.residenceType, "WITH_PARENTS"))
        assertEquals("Kos", ProfileOptions.labelFor(ProfileOptions.residenceType, "BOARDING_HOUSE"))
        assertEquals("Konghucu", ProfileOptions.labelFor(ProfileOptions.religion, "CONFUCIAN"))
    }

    /**
     * A row written before the enum existed — or by an import that predates it — still has to render
     * as something rather than vanish from the profile.
     */
    @Test
    fun `an unknown key renders as itself and a blank one as nothing`() {
        assertEquals("CAR", ProfileOptions.labelFor(ProfileOptions.transportationMode, "CAR"))
        assertNull(ProfileOptions.labelFor(ProfileOptions.residenceType, null))
        assertNull(ProfileOptions.labelFor(ProfileOptions.residenceType, "   "))
    }

    @Test
    fun `a multi-select column joins its labels and stays null when nothing is selected`() {
        assertEquals(
            "Tunanetra (Gangguan Penglihatan), Autis",
            ProfileOptions.labelsFor(ProfileOptions.specialNeeds, listOf("VISUAL_IMPAIRMENT", "AUTISM")),
        )
        assertNull(ProfileOptions.labelsFor(ProfileOptions.specialNeeds, emptyList()))
        assertNull(ProfileOptions.labelsFor(ProfileOptions.specialNeeds, null))
    }
}
