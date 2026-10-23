package com.android.feature.achievement.ui.create

sealed interface AchievementFormMode {

    val achievementId: String?

    val isEdit: Boolean get() = achievementId != null

    data object Create : AchievementFormMode {
        override val achievementId: String? = null
    }

    data class Edit(override val achievementId: String) : AchievementFormMode
}
