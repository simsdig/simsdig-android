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
    val isForbidden: Boolean = false,
    /**
     * Whether this reader may open the edit form on this record.
     *
     * Mirrors the three server rules that decide the same thing, so the entry point is offered only
     * where a save could actually land: a verifier may amend anything, and everyone else may amend
     * only their own submission, only while it is not already `APPROVED` (`E-120001`), and never a
     * school-level award (`E-120007`).
     */
    val canEdit: Boolean = false
)

sealed interface AchievementDetailEffect {
    data class ShowToast(val message: String) : AchievementDetailEffect
    data object NavigateBack : AchievementDetailEffect
    data class NavigateToEdit(val achievementId: String) : AchievementDetailEffect
}
