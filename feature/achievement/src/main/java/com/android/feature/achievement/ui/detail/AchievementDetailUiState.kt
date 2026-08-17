package com.android.feature.achievement.ui.detail

data class AchievementDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val achievement: AchievementDetailData? = null,
    val error: String? = null,
    /**
     * True when [error] is the server refusing access to a row that exists, rather than saying it
     * does not. The two arrive as separate registry codes and must not read the same on screen: a
     * participant told "tidak ditemukan" concludes their achievement was deleted (AND-104).
     */
    val isForbidden: Boolean = false
)

sealed interface AchievementDetailEffect {
    data class ShowToast(val message: String) : AchievementDetailEffect
    data object NavigateBack : AchievementDetailEffect
}
