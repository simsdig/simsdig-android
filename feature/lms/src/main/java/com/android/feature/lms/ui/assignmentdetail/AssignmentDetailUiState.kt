package com.android.feature.lms.ui.assignmentdetail

import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.CourseGroup
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.SubmissionStatus

data class AssignmentDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val assignment: AssignmentDetail? = null,
    val error: String? = null,
    // 404 for a student: scheduled or gone (SG-353). Not a failure to retry.
    val isUnavailable: Boolean = false,
    val answerDraft: String = "",
    val isSavingAnswer: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val removingAttachmentIds: Set<String> = emptySet(),
    val isSubmitting: Boolean = false,
    // E-160004 although the app read the window as open: a school backend older than SG-237 still
    // closes a RETURNED submission at the deadline. Kept so the form stays locked.
    val isClosedByServer: Boolean = false,
) {
    val status: SubmissionStatus
        get() = assignment?.submission?.status ?: SubmissionStatus.NOT_SUBMITTED

    val attachments: List<LmsAttachment>
        get() = assignment?.submission?.attachments.orEmpty()

    val group: CourseGroup?
        get() = assignment?.ownGroup

    val showsGroupSection: Boolean
        get() = group != null || assignment?.isWorkingAlone == true

    val workSectionTitle: String
        get() = if (group != null) "Pekerjaan Kelompok" else "Pekerjaan Saya"

    // Status and window are separate server-side gates; a teacher's return keeps the window open.
    val isEditable: Boolean
        get() = status.isEditable && !isClosedByServer && assignment?.isOpenForSubmission == true

    val isResubmit: Boolean
        get() = status == SubmissionStatus.RETURNED

    val canSubmit: Boolean
        get() = isEditable && !isBusy && (answerDraft.isNotBlank() || attachments.isNotEmpty())

    val canAddAttachment: Boolean
        get() = isEditable && !isBusy && attachments.size < SubmissionFileType.MAX_ATTACHMENTS

    val canUnsubmit: Boolean
        get() = assignment?.canUnsubmit == true && !isBusy

    val isDeadlineLocked: Boolean
        get() = status.isEditable && (isClosedByServer || assignment?.isOpenForSubmission == false)

    val isLateSubmit: Boolean
        get() = isEditable && assignment?.isOverdue == true

    private val isBusy: Boolean
        get() = isSubmitting || isUploadingAttachment
}

sealed interface AssignmentDetailEffect {
    data class ShowToast(val message: String) : AssignmentDetailEffect
    data object Celebrate : AssignmentDetailEffect
    data object NavigateBack : AssignmentDetailEffect
}
