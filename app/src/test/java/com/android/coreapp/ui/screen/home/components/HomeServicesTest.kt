package com.android.coreapp.ui.screen.home.components

import com.android.core.common.access.Ability
import com.android.coreapp.ui.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Beranda "Layanan Utama" list after the redesign: the eight Figma tiles first and in the
 * frame's order, every older tile still in the list behind "Lihat semua", and each one on the same
 * route and permission gate it had before.
 */
class HomeServicesTest {

    private val everyGrant = Ability.from(
        listOf(
            "submit:letter", "submit:attendance", "submit:achievement", "submit:extracurricular",
            "create:room-booking", "manage:class", "take:exam", "manage:student", "manage:teacher",
            "manage:staff"
        )
    )

    @Test
    fun `the eight Figma tiles come first, in the frame's order`() {
        val titles = homeServices(isStudent = true).permittedBy(everyGrant).take(PRIMARY_SERVICE_COUNT).map { it.title }
        assertEquals(
            listOf("Surat", "Kalender", "Presensi", "Prestasi", "Jadwal", "Ekskul", "Peminjaman Ruang", "Rombel"),
            titles
        )
    }

    @Test
    fun `no service is dropped - the rest follow for the Lihat semua sheet`() {
        val titles = homeServices(isStudent = true).permittedBy(everyGrant).map { it.title }
        assertEquals(
            listOf(
                "Surat", "Kalender", "Presensi", "Prestasi", "Jadwal", "Ekskul", "Peminjaman Ruang", "Rombel",
                "Ujian", "Kartu Pelajar", "Siswa", "Guru", "Tendik"
            ),
            titles
        )
    }

    @Test
    fun `every tile keeps its destination`() {
        val routes = homeServices(isStudent = true).associate { it.title to it.route }
        assertEquals(Screen.LetterList.route, routes["Surat"])
        assertEquals(Screen.Calendar.route, routes["Kalender"])
        assertEquals(Screen.Attendance.route, routes["Presensi"])
        assertEquals(Screen.AchievementList.route, routes["Prestasi"])
        assertEquals(Screen.Jadwal.route, routes["Jadwal"])
        assertEquals(Screen.ExtracurricularList.route, routes["Ekskul"])
        assertEquals(Screen.RoomBookingList.route, routes["Peminjaman Ruang"])
        assertEquals(Screen.ClassRosterList.route, routes["Rombel"])
        assertEquals(Screen.ExamList.route, routes["Ujian"])
        assertEquals(Screen.StudentCard.route, routes["Kartu Pelajar"])
        assertEquals(Screen.StudentDirectory.route, routes["Siswa"])
        assertEquals(Screen.TeacherDirectory.route, routes["Guru"])
        assertEquals(Screen.StaffDirectory.route, routes["Tendik"])
    }

    @Test
    fun `with no grant only the ungated Kalender and Jadwal show`() {
        val titles = homeServices(isStudent = false).permittedBy(Ability.EMPTY).map { it.title }
        assertEquals(listOf("Kalender", "Jadwal"), titles)
    }

    @Test
    fun `Kartu Pelajar follows the account type, not a permission`() {
        assertTrue(homeServices(isStudent = true).any { it.title == "Kartu Pelajar" })
        assertFalse(homeServices(isStudent = false).any { it.title == "Kartu Pelajar" })
    }

    @Test
    fun `the manage-all wildcard opens the admin tiles but not Presensi or Ujian`() {
        val titles = homeServices(isStudent = false).permittedBy(Ability.from(listOf("manage:all"))).map { it.title }
        assertFalse("Presensi" in titles)
        assertFalse("Ujian" in titles)
        assertTrue("Rombel" in titles)
        assertTrue("Siswa" in titles)
    }

    @Test
    fun `a single grant opens only its own tile`() {
        val titles = homeServices(isStudent = false).permittedBy(Ability.from(listOf("manage:student"))).map { it.title }
        assertEquals(listOf("Kalender", "Jadwal", "Siswa"), titles)
    }
}
