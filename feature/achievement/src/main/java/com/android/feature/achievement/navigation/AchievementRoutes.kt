package com.android.feature.achievement.navigation

object AchievementRoutes {

    const val ARG_ACHIEVEMENT_ID = "achievementId"

    const val LIST = "achievement/list"
    const val CREATE = "achievement/create"

    const val DETAIL = "achievement/detail/{$ARG_ACHIEVEMENT_ID}"

    fun detail(achievementId: String) = "achievement/detail/$achievementId"

    const val EDIT = "achievement/edit/{$ARG_ACHIEVEMENT_ID}"

    fun edit(achievementId: String) = "achievement/edit/$achievementId"
}
