package com.android.feature.attendance.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wording, and only wording.
 *
 * The attendance API is identical for all four roles — same slot, same windows, same server-owned
 * state — so nothing here may gate behaviour. What it decides is how the screen talks: the line
 * under the greeting, the heading over the checklist, and how prominent the outside-zone path is
 * for someone whose job routinely takes them out of the fence.
 */
class AttendanceRoleTest {

    @Test
    fun `the cached userType names the role, whatever case it arrives in`() {
        assertEquals(AttendanceRole.STUDENT, AttendanceRole.fromUserType("STUDENT"))
        assertEquals(AttendanceRole.TEACHER, AttendanceRole.fromUserType("teacher"))
        assertEquals(AttendanceRole.STAFF, AttendanceRole.fromUserType("Staff"))
    }

    /** Nothing about the punch depends on this, so an unknown value costs neutral copy, never a gate. */
    @Test
    fun `an unrecognised or missing userType falls back to the neutral copy`() {
        assertEquals(AttendanceRole.OTHER, AttendanceRole.fromUserType("PRINCIPAL"))
        assertEquals(AttendanceRole.OTHER, AttendanceRole.fromUserType(""))
        assertEquals(AttendanceRole.OTHER, AttendanceRole.fromUserType(null))
    }

    @Test
    fun `each role reads its own identity line`() {
        assertEquals("Siswa", AttendanceRole.STUDENT.identityLabel)
        assertEquals("Guru", AttendanceRole.TEACHER.identityLabel)
        assertEquals("Tenaga Kependidikan", AttendanceRole.STAFF.identityLabel)
        assertEquals("Warga sekolah", AttendanceRole.OTHER.identityLabel)
    }

    /**
     * Dinas luar, pelatihan and rapat are an ordinary part of the job for GTK, so the reason picker
     * reads as a plain choice for them; for a student the same picker means something went
     * off-script and keeps its warning tone.
     */
    @Test
    fun `being outside the zone is routine for GTK and exceptional for everyone else`() {
        assertTrue(AttendanceRole.TEACHER.outsideZoneIsRoutine)
        assertTrue(AttendanceRole.STAFF.outsideZoneIsRoutine)
        assertFalse(AttendanceRole.STUDENT.outsideZoneIsRoutine)
        assertFalse(AttendanceRole.OTHER.outsideZoneIsRoutine)
    }

    @Test
    fun `the checklist heading has three forms, and the role picks between two of them`() {
        assertEquals("Syarat presensi", AttendanceRole.STUDENT.requirementsTitle(isOutsideZone = false))
        assertEquals("Syarat presensi", AttendanceRole.TEACHER.requirementsTitle(isOutsideZone = false))
        assertEquals("Presensi di luar area", AttendanceRole.STUDENT.requirementsTitle(isOutsideZone = true))
        assertEquals("Presensi dinas luar", AttendanceRole.TEACHER.requirementsTitle(isOutsideZone = true))
        assertEquals("Presensi dinas luar", AttendanceRole.STAFF.requirementsTitle(isOutsideZone = true))
    }

    /**
     * Everyone goes home. This used to read "selesai" for GTK, which sat next to "Presensi pulang"
     * in the same screen and made the CTA read like a completion notice.
     */
    @Test
    fun `every role goes pulang`() {
        AttendanceRole.entries.forEach { role -> assertEquals("pulang", role.checkOutNoun) }
        assertEquals("Presensi pulang", AttendanceRole.STUDENT.checkOutAction)
    }
}
