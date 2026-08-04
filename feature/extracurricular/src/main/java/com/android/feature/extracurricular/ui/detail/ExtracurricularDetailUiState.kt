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
    /**
     * Whether the reader may apply at all. False until the session's permissions resolve, so the
     * button never appears for a moment before being taken away again.
     */
    val canJoin: Boolean = false,
    /** Whether this reader is the club's pembina (or an admin over every club). */
    val canManage: Boolean = false,
) {
    val showError: Boolean get() = !isLoading && detail == null && error != null

    /**
     * The bar at the bottom exists to invite an application or to report on one. Someone who
     * cannot apply and has no membership — a pembina, a member of staff — has nothing to read
     * there, so the bar itself goes rather than showing a button that would 403.
     */
    val showJoinBar: Boolean get() = canJoin || joinState != JoinState.Idle
}

sealed interface ExtracurricularDetailEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : ExtracurricularDetailEffect
}
