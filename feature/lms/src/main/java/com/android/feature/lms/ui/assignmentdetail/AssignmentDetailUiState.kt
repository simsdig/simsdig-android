package com.android.feature.lms.ui.assignmentdetail

import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.SubmissionStatus

data class AssignmentDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val assignment: AssignmentDetail? = null,
    val error: String? = null,
    /** The answer as the student types it. Plain text here, sanitized HTML on the wire. */
    val answerDraft: String = "",
    val isSavingAnswer: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    /** Attachments with a delete in flight — the row stays visible but inert until the server agrees. */
    val removingAttachmentIds: Set<String> = emptySet(),
    /** Covers both directions: turning the work in and taking it back. */
    val isSubmitting: Boolean = false,
    /**
     * The server refused a write because the deadline has closed (E-160004), although the app read
     * the window as open: a school backend older than SG-237 still closes a RETURNED submission at
     * the deadline. Kept for the life of the screen, so the form stays locked instead of failing again.
     */
    val isClosedByServer: Boolean = false,
) {
    val status: SubmissionStatus
        get() = assignment?.submission?.status ?: SubmissionStatus.NOT_SUBMITTED

    val attachments: List<LmsAttachment>
        get() = assignment?.submission?.attachments.orEmpty()

    /**
     * Whether the student may still change their work. Two independent gates, both enforced server-
     * side: the submission's status (DRAFT/RETURNED only) and its window
     * ([AssignmentDetail.isOpenForSubmission]), which a teacher's return keeps open past the deadline.
     */
    val isEditable: Boolean
        get() = status.isEditable && !isClosedByServer && assignment?.isOpenForSubmission == true

    /** A resubmit after the teacher returned the work, which the button names as such. */
    val isResubmit: Boolean
        get() = status == SubmissionStatus.RETURNED

    /** A turn-in needs something to turn in — the server accepts an empty one, a student rarely means it. */
    val canSubmit: Boolean
        get() = isEditable && !isBusy && (answerDraft.isNotBlank() || attachments.isNotEmpty())

    val canAddAttachment: Boolean
        get() = isEditable && !isBusy && attachments.size < SubmissionFileType.MAX_ATTACHMENTS

    val canUnsubmit: Boolean
        get() = assignment?.canUnsubmit == true && !isBusy

    /** Locked out by the clock rather than by status — worth saying out loud, it is not recoverable. */
    val isDeadlineLocked: Boolean
        get() = status.isEditable && (isClosedByServer || assignment?.isOpenForSubmission == false)

    /**
     * Whether turning the work in now stores it as late ([AssignmentDetail.isOverdue]). Only asked of
     * work that can still be turned in.
     */
    val isLateSubmit: Boolean
        get() = isEditable && assignment?.isOverdue == true

    private val isBusy: Boolean
        get() = isSubmitting || isUploadingAttachment
}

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
