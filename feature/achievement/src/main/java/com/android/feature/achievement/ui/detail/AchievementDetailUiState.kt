package com.android.feature.achievement.ui.detail

data class AchievementDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val achievement: AchievementDetailData? = null,
    val error: String? = null,
    val isForbidden: Boolean = false,
    val canEdit: Boolean = false
)

sealed interface AchievementDetailEffect {
    data class ShowToast(val message: String) : AchievementDetailEffect
    data object NavigateBack : AchievementDetailEffect
    data class NavigateToEdit(val achievementId: String) : AchievementDetailEffect
}
