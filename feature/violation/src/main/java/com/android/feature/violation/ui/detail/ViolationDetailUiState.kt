package com.android.feature.violation.ui.detail

import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationStatus

data class ViolationDetailUiState(
    val isLoading: Boolean = true,
    val report: ViolationReport? = null,
    val currentUserId: String? = null,
    /** A load failure that asking again can fix, such as being offline. */
    val error: String? = null,
    /** The report is gone or is not this account's to open: asking again cannot change that, so only Kembali is offered. */
    val unavailableMessage: String? = null,
    val showDeleteDialog: Boolean = false,
    val isDeleting: Boolean = false
) {
    val canDelete: Boolean
        get() = report?.canBeDeletedBy(currentUserId) == true

    val reviewNote: String?
        get() = report?.takeIf { it.status == ViolationStatus.REJECTED }?.reviewNote?.takeIf { it.isNotBlank() }

    val showsPoints: Boolean
        get() = report?.status == ViolationStatus.APPROVED
}

sealed interface ViolationDetailEffect {
    data class ShowToast(val message: String) : ViolationDetailEffect
    data class Deleted(val message: String) : ViolationDetailEffect
    data object NavigateBack : ViolationDetailEffect

    /** The report is gone, so the list the user came from still shows a row that no longer exists. */
    data object ListIsStale : ViolationDetailEffect
}
