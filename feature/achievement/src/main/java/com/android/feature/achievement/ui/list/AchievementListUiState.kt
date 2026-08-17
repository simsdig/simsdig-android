package com.android.feature.achievement.ui.list

import com.android.feature.achievement.ui.components.AchievementItemData
import com.android.feature.achievement.ui.components.FILTER_ALL

data class AchievementListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val achievements: List<AchievementItemData> = emptyList(),
    val filteredAchievements: List<AchievementItemData> = emptyList(),
    val selectedFilter: String = FILTER_ALL,
    val error: String? = null
)

sealed interface AchievementListEffect {
    data class ShowToast(val message: String) : AchievementListEffect
    data object NavigateBack : AchievementListEffect
    data object NavigateToCreate : AchievementListEffect
    data class NavigateToDetail(val achievementId: String) : AchievementListEffect
}
