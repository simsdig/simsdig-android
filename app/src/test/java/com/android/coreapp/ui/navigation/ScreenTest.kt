package com.android.coreapp.ui.navigation

import com.android.feature.directory.navigation.DirectoryRoutes
import com.android.feature.profile.navigation.ProfileRoutes
import com.android.feature.qrscan.navigation.QrScanRoutes
import com.android.feature.studentcard.navigation.StudentCardRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The route table, and the copies of it scattered across the feature modules.
 *
 * A feature may not depend on another feature, so several route strings are written out twice on
 * purpose — each duplicate carrying a comment that says "keep this identical", with nothing at all
 * enforcing it. `:app` is the one module that depends on every feature, so it is the only place the
 * two sides can be compared. A rename on one side alone now fails here instead of shipping a
 * destination nobody can reach.
 */
class ScreenTest {

    // ---- the parameterised routes, against their own placeholders ----

    @Test
    fun `a letter is opened at the route its own placeholder describes`() {
        assertEquals(
            Screen.LetterDetail.route.replace("{letterId}", "letter-7"),
            Screen.LetterDetail.createRoute("letter-7"),
        )
        assertEquals("letter/detail/letter-7", Screen.LetterDetail.createRoute("letter-7"))
    }

    @Test
    fun `a revision is opened at the route its own placeholder describes`() {
        assertEquals(
            Screen.LetterRevise.route.replace("{letterId}", "letter-7"),
            Screen.LetterRevise.createRoute("letter-7"),
        )
        assertEquals("letter/revise/letter-7", Screen.LetterRevise.createRoute("letter-7"))
    }

    @Test
    fun `an announcement is opened at the route its own placeholder describes`() {
        assertEquals(
            Screen.AnnouncementDetail.route.replace("{slug}", "libur-idul-adha"),
            Screen.AnnouncementDetail.createRoute("libur-idul-adha"),
        )
        assertEquals(
            "announcement/detail/libur-idul-adha",
            Screen.AnnouncementDetail.createRoute("libur-idul-adha"),
        )
    }

    @Test
    fun `a built route no longer carries a placeholder`() {
        assertTrue(Screen.LetterDetail.route.contains("{"))
        assertFalse(Screen.LetterDetail.createRoute("x").contains("{"))
        assertFalse(Screen.LetterRevise.createRoute("x").contains("{"))
        assertFalse(Screen.AnnouncementDetail.createRoute("x").contains("{"))
    }

    /** The two letter routes must not collide — they are different screens for the same id. */
    @Test
    fun `detail and revise are distinct destinations for the same letter`() {
        assertFalse(Screen.LetterDetail.createRoute("l-1") == Screen.LetterRevise.createRoute("l-1"))
    }

    // ---- the hand-duplicated routes ----

    @Test
    fun `the three directory tiles point at the routes the directory feature registers`() {
        assertEquals(DirectoryRoutes.STUDENT_LIST, Screen.StudentDirectory.route)
        assertEquals(DirectoryRoutes.TEACHER_LIST, Screen.TeacherDirectory.route)
        assertEquals(DirectoryRoutes.STAFF_LIST, Screen.StaffDirectory.route)
    }

    @Test
    fun `Kartu Pelajar points at the route the student-card feature registers`() {
        assertEquals(StudentCardRoutes.CARD, Screen.StudentCard.route)
    }

    @Test
    fun `the scanner points at the route the qrscan feature registers`() {
        assertEquals(QrScanRoutes.SCANNER, Screen.QrScan.route)
    }

    @Test
    fun `the profile drill-downs point at the routes the profile feature registers`() {
        assertEquals(ProfileRoutes.EDIT, Screen.EditProfile.route)
        assertEquals(ProfileRoutes.PRIVACY_POLICY, Screen.PrivacyPolicy.route)
        assertEquals(ProfileRoutes.TERMS_CONDITIONS, Screen.TermsConditions.route)
        assertEquals(ProfileRoutes.SETTINGS, Screen.Settings.route)
        assertEquals(ProfileRoutes.ACCOUNT_SECURITY, Screen.AccountSecurity.route)
        assertEquals(ProfileRoutes.LOGIN_HISTORY, Screen.LoginHistory.route)
    }

    /** The other direction: destinations `:app` owns and the profile tab pushes onto the root. */
    @Test
    fun `the profile tab's external destinations are the ones app registers`() {
        assertEquals(ProfileRoutes.EXTERNAL_ATTENDANCE_HISTORY, Screen.AttendanceHistory.route)
        assertEquals(ProfileRoutes.EXTERNAL_LETTER_LIST, Screen.LetterList.route)
        assertEquals(ProfileRoutes.EXTERNAL_SCHOOL_SELECTION, Screen.SchoolSelection.route)
    }

    /** Feature to feature, with `:app` not even in the middle: student-card pushes the edit form. */
    @Test
    fun `the student card's link to the profile form matches the profile feature's own route`() {
        assertEquals(ProfileRoutes.EDIT, StudentCardRoutes.EXTERNAL_PROFILE_EDIT)
    }

    // ---- the table as a whole ----

    @Test
    fun `no two destinations answer to the same route`() {
        val routes = listOf(
            Screen.Splash, Screen.SchoolSelection, Screen.Home, Screen.Kelas,
            Screen.Profile, Screen.EditProfile, Screen.PrivacyPolicy, Screen.TermsConditions,
            Screen.AccountSecurity, Screen.LoginHistory,
            Screen.LetterList, Screen.LetterDetail, Screen.LetterCreate, Screen.LetterRevise,
            Screen.AnnouncementList, Screen.AnnouncementDetail,
            Screen.Attendance, Screen.AttendanceHistory,
            Screen.AchievementList, Screen.AchievementCreate,
            Screen.ExtracurricularList, Screen.Calendar, Screen.Jadwal,
            Screen.RoomBookingList, Screen.ExamList, Screen.StudentCard, Screen.ClassRosterList,
            Screen.StudentDirectory, Screen.TeacherDirectory, Screen.StaffDirectory,
            Screen.QrScan, Screen.NotificationList, Screen.Settings,
        ).map { it.route }

        assertEquals(routes.size, routes.toSet().size)
        assertTrue(routes.none { it.isBlank() })
    }

    /**
     * The three directory routes differ only by the `kind` the shared `directory/list/{kind}` route
     * is parameterised with — which is what gives each tile its own back-stack entry, ViewModel and
     * scroll position.
     */
    @Test
    fun `each directory tile is a route of its own, not one route with an argument`() {
        val listed = setOf(
            Screen.StudentDirectory.route,
            Screen.TeacherDirectory.route,
            Screen.StaffDirectory.route,
        )

        assertEquals(3, listed.size)
        assertTrue(listed.all { it.startsWith("directory/list/") })
        assertTrue(listed.none { it == DirectoryRoutes.LIST })
    }
}
