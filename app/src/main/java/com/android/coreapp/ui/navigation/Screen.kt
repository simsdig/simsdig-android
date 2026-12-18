package com.android.coreapp.ui.navigation

sealed class Screen(val route: String){
    object Splash: Screen("splash")
    object SchoolSelection: Screen("school_selection")

    object Home: Screen("dashboard")

    object Kelas: Screen("kelas")

    object Profile: Screen("profile")
    object EditProfile: Screen("profile/edit")
    object PrivacyPolicy: Screen("profile/privacy-policy")
    object TermsConditions: Screen("profile/terms-conditions")
    object AccountSecurity: Screen("profile/account-security")
    object LoginHistory: Screen("profile/login-history")

    object LetterList: Screen("letter/list")
    object LetterDetail: Screen("letter/detail/{letterId}"){
        fun createRoute(id: String) = "letter/detail/$id"
    }
    object LetterCreate: Screen("letter/create")
    object LetterRevise: Screen("letter/revise/{letterId}"){
        fun createRoute(id: String) = "letter/revise/$id"
    }

    object AnnouncementList: Screen("announcement/list")
    object AnnouncementDetail: Screen("announcement/detail/{slug}"){
        fun createRoute(slug: String) = "announcement/detail/$slug"
    }

    object Attendance: Screen("attendance")
    object AttendanceHistory: Screen("attendance/history")

    object AchievementList: Screen("achievement/list")
    object AchievementCreate: Screen("achievement/create")

    object ExtracurricularList: Screen("extracurricular/list")

    object Calendar: Screen("calendar")

    object Jadwal: Screen("jadwal")

    object RoomBookingList: Screen("room-booking/list")

    object ExamList: Screen("cbt/exam/list")

    object StudentCard: Screen("student-card")

    // Pelanggaran — submit:violation or manage:violation. Mirrors :feature:violation's ViolationRoutes.LIST.
    object ViolationList: Screen("violation_list")

    object ClassRosterList: Screen("class-roster/list")

    object StudentDirectory: Screen("directory/list/STUDENT")
    object TeacherDirectory: Screen("directory/list/TEACHER")
    object StaffDirectory: Screen("directory/list/STAFF")

    object QrScan: Screen("qr/scan")

    object NotificationList: Screen("notification/list")

    object Settings: Screen("settings")
}
