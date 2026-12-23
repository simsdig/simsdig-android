package com.android.core.assessment.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The exam and the quiz share the notice, so each must read as its own (SG-733). */
class LocationAccessTest {

    @Test
    fun `the message names what is taken and what to do about it`() {
        assertEquals(
            "Ujian ini wajib mengirim lokasi. Izinkan akses lokasi untuk melanjutkan.",
            LocationAccess.PERMISSION_MISSING.message("Ujian"),
        )
        assertEquals(
            "Kuis ini wajib mengirim lokasi. Aktifkan lokasi (GPS) di HP-mu untuk melanjutkan.",
            LocationAccess.SERVICE_OFF.message("Kuis"),
        )
        assertNull(LocationAccess.READY.message("Kuis"))
    }
}
