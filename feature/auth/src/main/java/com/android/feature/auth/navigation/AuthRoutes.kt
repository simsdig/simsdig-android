package com.android.feature.auth.navigation

/**
 * Public navigation surface of the auth feature. Auth is the app ENTRY flow (splash → login or
 * school selection), registered on :app's OUTER NavHost via [authNavGraph].
 *
 * Route strings are kept identical to the legacy :app `Screen.Splash/Login/SchoolSelection`
 * ("splash", "login", "school_selection") so :app callers (MainActivity start destination, the
 * SessionExpiredEvent handler in NavigationGraph) keep working unchanged.
 */
object AuthRoutes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val SCHOOL_SELECTION = "school_selection"

    /** :app dashboard entry the auth flow navigates to after a successful session. Owned by :app. */
    const val HOME = "main_screen"
}
