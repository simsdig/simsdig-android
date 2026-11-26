package com.android.feature.achievement.ui.detail

import com.android.core.designsystem.components.toast.ToastType

data class AchievementDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val achievement: AchievementDetailData? = null,
    val error: String? = null,
    val isForbidden: Boolean = false,
    val canEdit: Boolean = false,
    val canVerify: Boolean = false,
    val canDelete: Boolean = false,
    val isActing: Boolean = false,
    val rejectDialog: RejectDialogState = RejectDialogState(),
    val isDeleteConfirmVisible: Boolean = false
)

data class RejectDialogState(
    val isVisible: Boolean = false,
    val note: String = "",
    val error: String? = null
) {

    val canSubmit: Boolean get() = note.isNotBlank()
}

sealed interface AchievementDetailEffect {
    data class ShowToast(val message: String) : AchievementDetailEffect
    data object NavigateBack : AchievementDetailEffect
    data class NavigateToEdit(val achievementId: String) : AchievementDetailEffect

    /** The status changed here, so the list behind this screen is out of date. */
    data object ListChanged : AchievementDetailEffect

    /** A toast shown by the screen, which outlives this ViewModel where a ViewModel call would not. */
    data class ShowMessage(val message: String, val type: ToastType) : AchievementDetailEffect

    /** Marks the list stale and pops back; [message] is shown first. */
    data class Deleted(val message: String) : AchievementDetailEffect
}
