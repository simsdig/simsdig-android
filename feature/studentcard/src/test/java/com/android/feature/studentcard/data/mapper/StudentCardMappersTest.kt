package com.android.feature.studentcard.data.mapper

import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityDto
import com.android.feature.studentcard.domain.model.StudentCardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentCardMappersTest {

    private fun dto(
        status: String?,
        eligible: Boolean?,
        missingCount: Int? = null,
        photoMissing: Boolean? = null,
    ) = StudentCardEligibilityDto(status, eligible, missingCount, photoMissing)

    @Test
    fun `a ready card maps to an eligible state with nothing missing`() {
        val mapped = dto("READY", eligible = true, missingCount = 0, photoMissing = false).toDomain()

        assertEquals(StudentCardStatus.READY, mapped.status)
        assertTrue(mapped.eligible)
        assertEquals(0, mapped.missingFieldCount)
        assertFalse(mapped.photoMissing)
    }

    @Test
    fun `a former student with a complete profile is still eligible`() {
        val mapped = dto("EXPIRED", eligible = true, missingCount = 0, photoMissing = false).toDomain()

        assertEquals(StudentCardStatus.FORMER_STUDENT, mapped.status)
        assertTrue(mapped.eligible)
    }

    @Test
    fun `the photo is taken out of the servers count`() {
        val mapped = dto("INCOMPLETE", eligible = false, missingCount = 35, photoMissing = true).toDomain()

        assertFalse(mapped.eligible)
        assertEquals(34, mapped.missingFieldCount)
        assertTrue(mapped.photoMissing)
    }

    @Test
    fun `with a photo the servers count is the number of fields`() {
        val mapped = dto("INCOMPLETE", eligible = false, missingCount = 2, photoMissing = false).toDomain()

        assertEquals(2, mapped.missingFieldCount)
        assertFalse(mapped.photoMissing)
    }

    @Test
    fun `a missing photo without a count never makes the number negative`() {
        val mapped = dto("INCOMPLETE", eligible = false, photoMissing = true).toDomain()

        assertEquals(0, mapped.missingFieldCount)
        assertTrue(mapped.photoMissing)
    }

    @Test
    fun `an entirely absent body still produces a renderable state`() {
        val mapped = (null as StudentCardEligibilityDto?).toDomain()

        assertEquals(StudentCardStatus.UNKNOWN, mapped.status)
        assertEquals(0, mapped.missingFieldCount)
        assertFalse(mapped.photoMissing)
    }

    @Test
    fun `a status this build cannot read is given the benefit of the doubt`() {
        // No verdict and nothing missing: the PDF request is the real gate, so the screen tries it
        // rather than declaring the student cardless over a word it has not been taught.
        val mapped = dto("Menunggu Verifikasi", eligible = null).toDomain()

        assertEquals(StudentCardStatus.UNKNOWN, mapped.status)
        assertTrue(mapped.eligible)
    }

    @Test
    fun `an unreadable status with something missing is still locked`() {
        assertFalse(dto("Menunggu Verifikasi", eligible = null, missingCount = 1).toDomain().eligible)
        assertFalse(dto("Menunggu Verifikasi", eligible = null, photoMissing = true).toDomain().eligible)
    }

    @Test
    fun `the servers own verdict wins over anything inferred from the status`() {
        val mapped = dto("READY", eligible = false).toDomain()

        assertFalse(mapped.eligible)
    }
}
