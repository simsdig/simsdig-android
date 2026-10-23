package com.android.feature.lms.ui.materialdetail

import com.android.feature.lms.domain.model.MaterialDetail

data class MaterialDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val material: MaterialDetail? = null,
    val error: String? = null,
    val isMarkingComplete: Boolean = false,
)

sealed interface MaterialDetailEffect {
    data class ShowToast(val message: String) : MaterialDetailEffect
    data object Celebrate : MaterialDetailEffect
    data object NavigateBack : MaterialDetailEffect
}
