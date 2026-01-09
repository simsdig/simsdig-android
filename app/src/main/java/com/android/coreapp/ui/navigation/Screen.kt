package com.android.coreapp.ui.navigation

sealed class Screen(val route: String){
    // Auth
    object Splash: Screen("splash")
    object Login: Screen("login")

    // Dashboard
    object Home: Screen("dashboard")
    object Profile: Screen("profile")

    // Letter
    object LetterList: Screen("letter/list")
    object LetterDetail: Screen("letter/detail/{letterId}"){
        fun createRoute(id: String) = "letter/detail/$id"
    }
    object LetterCreate: Screen("letter/create")

    // Settings
    object Settings: Screen("settings")
}
