package com.android.coreapp.ui.navigation

sealed class Screen(val route: String){
    // Auth
    object Splash: Screen("splash")
    object SchoolSelection: Screen("school_selection")
    object Login: Screen("login")

    // Dashboard
    object Home: Screen("dashboard")

    // Profile
    object Profile: Screen("profile")
    object EditProfile: Screen("profile/edit")
    object PrivacyPolicy: Screen("profile/privacy-policy")
    object TermsConditions: Screen("profile/terms-conditions")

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
    object AnnouncementDetail: Screen("announcement/detail/{announcementId}"){
        fun createRoute(id: Int) = "announcement/detail/$id"
    }

    // Attendance
    object Attendance: Screen("attendance")
    object AttendanceHistory: Screen("attendance/history")

    // Settings
    object Settings: Screen("settings")
}
