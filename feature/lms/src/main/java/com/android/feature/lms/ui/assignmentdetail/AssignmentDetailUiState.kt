package com.android.feature.lms.ui.assignmentdetail

import com.android.feature.lms.domain.model.AssignmentDetail

data class AssignmentDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val assignment: AssignmentDetail? = null,
    val error: String? = null,
    val pickedFileName: String? = null,
    val isSubmitting: Boolean = false,
)

/**
 * One-off UI effects (toast/navigation) — replayed once, never part of state.
 * User intents are plain public functions on [AssignmentDetailViewModel], not a sealed Event.
 */
sealed interface AssignmentDetailEffect {
    data class ShowToast(val message: String) : AssignmentDetailEffect
    /** Submission succeeded — play the success overlay. */
    data object Celebrate : AssignmentDetailEffect
    data object NavigateBack : AssignmentDetailEffect
}
