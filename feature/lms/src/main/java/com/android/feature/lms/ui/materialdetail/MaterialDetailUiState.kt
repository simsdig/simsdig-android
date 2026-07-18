package com.android.feature.lms.ui.materialdetail

import com.android.feature.lms.domain.model.MaterialDetail

data class MaterialDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val material: MaterialDetail? = null,
    val error: String? = null,
    val isMarkingComplete: Boolean = false,
)

/**
 * One-off UI effects (toast/navigation) — replayed once, never part of state.
 * User intents are plain public functions on [MaterialDetailViewModel], not a sealed Event.
 */
sealed interface MaterialDetailEffect {
    data class ShowToast(val message: String) : MaterialDetailEffect
    /** Material was just marked complete on the server — play the celebration overlay. */
    data object Celebrate : MaterialDetailEffect
    data object NavigateBack : MaterialDetailEffect
}
