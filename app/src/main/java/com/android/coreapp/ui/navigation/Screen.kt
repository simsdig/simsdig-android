package com.android.coreapp.ui.navigation

sealed class Screen(val route: String){
    // Auth
    object Splash: Screen("splash")
    object SchoolSelection: Screen("school_selection")

    // Dashboard
    object Home: Screen("dashboard")

    // Kelas
    object Kelas: Screen("kelas")

    // Profile
    object Profile: Screen("profile")
    object EditProfile: Screen("profile/edit")
    object PrivacyPolicy: Screen("profile/privacy-policy")
    object TermsConditions: Screen("profile/terms-conditions")
    object AccountSecurity: Screen("profile/account-security")
    object LoginHistory: Screen("profile/login-history")

    // Letter
    object LetterList: Screen("letter/list")
    object LetterDetail: Screen("letter/detail/{letterId}"){
        fun createRoute(id: String) = "letter/detail/$id"
    }
    object LetterCreate: Screen("letter/create")
    object LetterRevise: Screen("letter/revise/{letterId}"){
        fun createRoute(id: String) = "letter/revise/$id"
    }

    // Announcement
    object AnnouncementList: Screen("announcement/list")
    object AnnouncementDetail: Screen("announcement/detail/{slug}"){
        fun createRoute(slug: String) = "announcement/detail/$slug"
    }

    // Attendance
    object Attendance: Screen("attendance")
    object AttendanceHistory: Screen("attendance/history")

    // Achievement (Prestasi)
    object AchievementList: Screen("achievement/list")
    object AchievementCreate: Screen("achievement/create")

    // Extracurricular (Ekstrakurikuler)
    object ExtracurricularList: Screen("extracurricular/list")

    // School Calendar (Kalender Sekolah)
    object Calendar: Screen("calendar")

    // Class Schedule (Jadwal Pelajaran)
    object Jadwal: Screen("jadwal")

    // Room Booking (Peminjaman Ruangan) — guru & tendik/staf only
    object RoomBookingList: Screen("room-booking/list")

    // CBT (Ujian) — student-only
    object ExamList: Screen("cbt/exam/list")

    // Kartu Pelajar — student-only. Mirrors :feature:studentcard's StudentCardRoutes.CARD.
    object StudentCard: Screen("student-card")

    // Class Roster (Kelola Kelas / Rombel) — admin only, manage:class
    object ClassRosterList: Screen("class-roster/list")

    // Direktori Pengguna — one list screen per population, each on its own permission
    // (manage:student / manage:teacher / manage:staff). Routes mirror :feature:directory's
    // DirectoryRoutes, which is parameterised by kind.
    object StudentDirectory: Screen("directory/list/STUDENT")
    object TeacherDirectory: Screen("directory/list/TEACHER")
    object StaffDirectory: Screen("directory/list/STAFF")

    // Core QR scanner — a destination of its own, not part of any one feature: the app posts what
    // it decoded and the server decides which feature the code belonged to (AND-93). Mirrors
    // :feature:qrscan's QrScanRoutes.SCANNER.
    object QrScan: Screen("qr/scan")

    // Notification inbox — a destination of its own rather than a dropdown anchored to the bell
    // (AND-137). Registered on the root graph, so it opens full-screen over the bottom bar.
    object NotificationList: Screen("notification/list")

    // Settings
    object Settings: Screen("settings")
}
