package com.android.feature.studentcard.data.mapper

import com.android.feature.studentcard.data.remote.dto.MissingFieldDto
import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityDto
import com.android.feature.studentcard.domain.model.StudentCardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentCardMappersTest {

    @Test
    fun `a ready card maps to an eligible state with no blockers`() {
        val mapped = StudentCardEligibilityDto(status = "Siap", eligible = true, missingFields = emptyList()).toDomain()

        assertEquals(StudentCardStatus.READY, mapped.status)
        assertTrue(mapped.eligible)
        assertTrue(mapped.blockers.isEmpty())
    }

    @Test
    fun `missing fields are kept verbatim and in the servers order`() {
        val mapped = StudentCardEligibilityDto(
            status = "Belum lengkap",
            eligible = false,
            missingFields = listOf(
                MissingFieldDto(field = "profile.nik", label = "NIK"),
                MissingFieldDto(field = "profile.birthPlace", label = "Tempat Lahir"),
            ),
        ).toDomain()

        assertFalse(mapped.eligible)
        assertEquals(listOf("NIK", "Tempat Lahir"), mapped.blockers.map { it.label })
    }

    @Test
    fun `every missing profile field is one the student can go and fill in`() {
        val mapped = StudentCardEligibilityDto(
            status = "Belum lengkap",
            eligible = false,
            missingFields = listOf(MissingFieldDto(field = "profile.nik", label = "NIK")),
        ).toDomain()

        assertTrue(mapped.blockers.all { it.fixable })
    }

    @Test
    fun `a row with no label is dropped rather than rendered as an empty line`() {
        val mapped = StudentCardEligibilityDto(
            status = "Belum lengkap",
            eligible = false,
            missingFields = listOf(
                MissingFieldDto(field = "profile.nik", label = null),
                MissingFieldDto(field = "profile.hobby", label = "   "),
                MissingFieldDto(field = "profile.dream", label = "Cita-cita"),
            ),
        ).toDomain()

        assertEquals(listOf("Cita-cita"), mapped.blockers.map { it.label })
    }

    @Test
    fun `an entirely absent body still produces a renderable state`() {
        val mapped = (null as StudentCardEligibilityDto?).toDomain()

        assertEquals(StudentCardStatus.UNKNOWN, mapped.status)
        assertTrue(mapped.blockers.isEmpty())
    }

    @Test
    fun `a status this build cannot read is given the benefit of the doubt`() {
        // No verdict and no blockers: the PDF request is the real gate, so the screen tries it
        // rather than declaring the student cardless over a word it has not been taught.
        val mapped = StudentCardEligibilityDto(
            status = "Menunggu Verifikasi",
            eligible = null,
            missingFields = null,
        ).toDomain()

        assertEquals(StudentCardStatus.UNKNOWN, mapped.status)
        assertTrue(mapped.eligible)
    }

    @Test
    fun `an unreadable status with blockers is still locked`() {
        val mapped = StudentCardEligibilityDto(
            status = "Menunggu Verifikasi",
            eligible = null,
            missingFields = listOf(MissingFieldDto(field = "profile.nik", label = "NIK")),
        ).toDomain()

        assertFalse(mapped.eligible)
    }

    @Test
    fun `the servers own verdict wins over anything inferred from the status`() {
        val mapped = StudentCardEligibilityDto(status = "Siap", eligible = false, missingFields = null).toDomain()

        assertFalse(mapped.eligible)
    }
}
