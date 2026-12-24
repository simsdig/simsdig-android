package com.android.feature.achievement.ui.list

import com.android.feature.achievement.ui.components.AchievementItemData
import com.android.feature.achievement.ui.components.AchievementStatusFilter
import com.android.feature.achievement.ui.components.FILTER_ALL

data class AchievementListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val achievements: List<AchievementItemData> = emptyList(),
    val selectedFilter: String = FILTER_ALL,
    val isVerifier: Boolean = false,
    val selectedStatus: AchievementStatusFilter = AchievementStatusFilter.ALL,
    val error: String? = null
) {

    val filteredAchievements: List<AchievementItemData>
        get() = if (selectedFilter == FILTER_ALL) {
            achievements
        } else {
            achievements.filter { it.type.label == selectedFilter }
        }

    /** Why the list is empty when it could not be read. A filter without a match is no failure. */
    val loadError: String? get() = error?.takeIf { !isLoading && achievements.isEmpty() }

    /** A verifier's list is the school's, so "yours" and "create one" do not apply to it. */
    val emptyDescription: String
        get() = when {
            !isVerifier ->
                "Anda belum memiliki prestasi.\nAjukan prestasi baru dengan menekan tombol di bawah."
            selectedStatus == AchievementStatusFilter.ALL && selectedFilter == FILTER_ALL ->
                "Belum ada prestasi yang diajukan."
            else -> "Tidak ada prestasi yang sesuai dengan filter ini."
        }
}

sealed interface AchievementListEffect {
    data class ShowToast(val message: String) : AchievementListEffect
    data object NavigateBack : AchievementListEffect
    data object NavigateToCreate : AchievementListEffect
    data class NavigateToDetail(val achievementId: String) : AchievementListEffect
}
