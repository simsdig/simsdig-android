package com.android.feature.studentcard.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudentCardStatusTest {

    @Test
    fun `decodes the three codes Core sends`() {
        assertEquals(StudentCardStatus.READY, StudentCardStatus.from("READY"))
        assertEquals(StudentCardStatus.INCOMPLETE, StudentCardStatus.from("INCOMPLETE"))
        assertEquals(StudentCardStatus.FORMER_STUDENT, StudentCardStatus.from("EXPIRED"))
    }

    @Test
    fun `decodes the Indonesian words as well`() {
        assertEquals(StudentCardStatus.READY, StudentCardStatus.from("Siap"))
        assertEquals(StudentCardStatus.INCOMPLETE, StudentCardStatus.from("Belum lengkap"))
        assertEquals(StudentCardStatus.FORMER_STUDENT, StudentCardStatus.from("Tidak Berlaku"))
    }

    @Test
    fun `matching ignores case and surrounding whitespace`() {
        assertEquals(StudentCardStatus.READY, StudentCardStatus.from("  SIAP "))
        assertEquals(StudentCardStatus.FORMER_STUDENT, StudentCardStatus.from("tidak berlaku"))
    }

    @Test
    fun `labels are the servers own words, never translated`() {
        assertEquals("Siap", StudentCardStatus.READY.label)
        assertEquals("Belum lengkap", StudentCardStatus.INCOMPLETE.label)
        assertEquals("Tidak Berlaku", StudentCardStatus.FORMER_STUDENT.label)
    }

    @Test
    fun `a value added later decodes to UNKNOWN instead of throwing`() {
        assertEquals(StudentCardStatus.UNKNOWN, StudentCardStatus.from("Menunggu Verifikasi"))
        assertEquals(StudentCardStatus.UNKNOWN, StudentCardStatus.from(null))
        assertEquals(StudentCardStatus.UNKNOWN, StudentCardStatus.from(""))
    }

    @Test
    fun `an unknown status carries no label, so nothing is mislabelled`() {
        assertNull(StudentCardStatus.UNKNOWN.label)
    }
}
