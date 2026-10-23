package com.android.feature.attendance.ui.submission

import android.net.Uri
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.SubmittableStatus

data class AttendanceSubmissionUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val statuses: List<SubmittableStatus> = emptyList(),
    val today: String? = null,

    val selectedStatus: AttendanceOutcome? = null,
    val fromDate: String = "",
    val toDate: String = "",
    val note: String = "",
    val evidenceUri: Uri? = null,
    val isEvidencePdf: Boolean = false,
    val isPreparingEvidence: Boolean = false,
    val dateError: String? = null,
    val evidenceError: String? = null,
    val isSubmitting: Boolean = false,

    val upcoming: List<AttendanceRecord> = emptyList(),
    val isLoadingUpcoming: Boolean = false,
    val upcomingError: String? = null,
    val pendingCancelDate: String? = null,
    val cancellingDate: String? = null
) {
    val selected: SubmittableStatus?
        get() = statuses.firstOrNull { it.status == selectedStatus }

    val allowsRange: Boolean
        get() = selected?.allowsRange == true

    val requiresEvidence: Boolean
        get() = selected?.requiresEvidence == true

    val hasEvidence: Boolean
        get() = evidenceUri != null

    val canSubmit: Boolean
        get() = selected != null && fromDate.isNotBlank() && (!allowsRange || toDate.isNotBlank()) &&
            !isSubmitting && !isPreparingEvidence
}

sealed interface AttendanceSubmissionEffect {
    data class ShowToast(val message: String, val type: ToastType = ToastType.INFO) : AttendanceSubmissionEffect

    data object StatusChanged : AttendanceSubmissionEffect
}
