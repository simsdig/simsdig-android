package com.android.feature.achievement.navigation

/**
 * Public navigation surface of the achievement feature. :app consumes [achievementNavGraph], which
 * registers every full-screen destination, without referencing any internal screen/ViewModel.
 *
 * Route strings are kept identical to the legacy :app `Screen.AchievementList` / `Screen.AchievementCreate`
 * ("achievement/list", "achievement/create") so existing callers (home menu / list FAB) keep working.
 */
object AchievementRoutes {

    /** The nav argument name, shared by the route template and the screen that reads it back. */
    const val ARG_ACHIEVEMENT_ID = "achievementId"

    const val LIST = "achievement/list"
    const val CREATE = "achievement/create"

    /**
     * One achievement, opened from a list row or from an `ACHIEVEMENT_SUBMITTED` notification —
     * whose `entityId` is exactly this id (AND-104).
     */
    const val DETAIL = "achievement/detail/{$ARG_ACHIEVEMENT_ID}"

    fun detail(achievementId: String) = "achievement/detail/$achievementId"

    /**
     * The same form as [CREATE], opened on an existing achievement. Reached from the detail screen,
     * which is also where the "may this reader edit it at all" question is answered.
     */
    const val EDIT = "achievement/edit/{$ARG_ACHIEVEMENT_ID}"

    fun edit(achievementId: String) = "achievement/edit/$achievementId"
}
