package com.android.feature.achievement.navigation

/**
 * Public navigation surface of the achievement feature. :app consumes [achievementNavGraph], which
 * registers both full-screen destinations, without referencing any internal screen/ViewModel.
 *
 * Route strings are kept identical to the legacy :app `Screen.AchievementList` / `Screen.AchievementCreate`
 * ("achievement/list", "achievement/create") so existing callers (home menu / list FAB) keep working.
 */
object AchievementRoutes {
    const val LIST = "achievement/list"
    const val CREATE = "achievement/create"
}
