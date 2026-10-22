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
) {
    val status: SubmissionStatus
        get() = assignment?.submission?.status ?: SubmissionStatus.NOT_SUBMITTED

    val attachments: List<LmsAttachment>
        get() = assignment?.submission?.attachments.orEmpty()

    /**
     * Whether the student may still change their work. Two independent gates, both enforced server-
     * side: the submission's status (DRAFT/RETURNED only) and the assignment's deadline window.
     * A teacher's return reopens that one submission, so RETURNED skips the window: past the
     * deadline, with late work off, or on a closed assignment, it can still be resubmitted.
     */
    val isEditable: Boolean
        get() = status.isEditable && assignment != null && (isReturned || assignment.isWindowOpen)

    /** A turn-in needs something to turn in — the server accepts an empty one, a student rarely means it. */
    val canSubmit: Boolean
        get() = isEditable && !isBusy && (answerDraft.isNotBlank() || attachments.isNotEmpty())

    val canAddAttachment: Boolean
        get() = isEditable && !isBusy && attachments.size < SubmissionFileType.MAX_ATTACHMENTS

    val canUnsubmit: Boolean
        get() = assignment?.canUnsubmit == true && !isBusy

    /**
     * Locked out by the clock rather than by status — worth saying out loud, it is not recoverable.
     * Never true for RETURNED, which the clock does not lock.
     */
    val isDeadlineLocked: Boolean
        get() = status.isEditable && !isReturned && assignment?.isWindowOpen == false

    /**
     * Whether turning in now counts as late. A resubmit after a return is not judged by the clock:
     * the server keeps it SUBMITTED, or LATE only when the returned hand-in already was.
     */
    val isLateSubmit: Boolean
        get() = !isReturned && assignment?.isPastDue == true

    private val isReturned: Boolean
        get() = status == SubmissionStatus.RETURNED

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
