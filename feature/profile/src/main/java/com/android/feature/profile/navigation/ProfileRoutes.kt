package com.android.feature.profile.navigation

/**
 * Public navigation surface of the profile feature. :app consumes [ProfileTabRoute] for the "Profil"
 * bottom-tab content and [profileNavGraph] for the full-screen drill-downs (edit + legal), without
 * referencing any internal screen/ViewModel.
 *
 * The feature-owned route strings are kept identical to the previous :app values so existing callers
 * keep working. The `EXTERNAL_*` constants are :app-owned destinations the profile tab pushes onto
 * the root graph.
 */
object ProfileRoutes {
    // Feature-owned drill-down routes (registered by [profileNavGraph]).
    const val EDIT = "profile/edit"
    const val CHANGE_PASSWORD = "profile/change-password"
    const val ACCOUNT_SECURITY = "profile/account-security"
    const val LOGIN_HISTORY = "profile/login-history"
    const val PRIVACY_POLICY = "profile/privacy-policy"
    const val TERMS_CONDITIONS = "profile/terms-conditions"

    // Kept identical to :app's Screen.Settings — the two route tables are duplicated, not shared.
    const val SETTINGS = "settings"

    // External (:app-owned) destinations the profile tab navigates to on the root graph.
    const val EXTERNAL_ATTENDANCE_HISTORY = "attendance/history"
    const val EXTERNAL_LETTER_LIST = "letter/list"
    const val EXTERNAL_SCHOOL_SELECTION = "school_selection"
}
