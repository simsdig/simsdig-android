package com.android.feature.extracurricular.ui.detail

import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.ui.JoinState

data class ExtracurricularDetailUiState(
    val isLoading: Boolean = false,
    val detail: ExtracurricularDetail? = null,
    val error: String? = null,
    val isJoining: Boolean = false,
    val joinState: JoinState = JoinState.Idle,
    /** The advisor's reason, when the application was turned down and they gave one. */
    val rejectionNote: String? = null,
    val showConfirm: Boolean = false,
) {
    val showError: Boolean get() = !isLoading && detail == null && error != null
}

sealed interface ExtracurricularDetailEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : ExtracurricularDetailEffect
}
