package com.android.feature.lms.ui.assignmentdetail

import com.android.feature.lms.LONG_PAST
import com.android.feature.lms.assignmentDetail
import com.android.feature.lms.attachment
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.submission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the tugas screen offers, and what it refuses to offer.
 *
 * Every gate here is two independent conditions the server enforces separately — the submission's
 * status and the assignment's deadline window — so a state that satisfies one is deliberately not
 * enough. The one exception is RETURNED: a teacher's return reopens that submission whatever the
 * clock says. The deadline arithmetic underneath is already pinned by `AssignmentWindowTest`; this
 * is the layer that turns it into buttons.
 */
class AssignmentDetailUiStateTest {

    @Test
    fun `an assignment nobody has started reads as not submitted with nothing attached`() {
        val state = AssignmentDetailUiState(assignment = assignmentDetail(submission = null))

        assertEquals(SubmissionStatus.NOT_SUBMITTED, state.status)
        assertEquals(emptyList<Any>(), state.attachments)
        assertTrue(state.isEditable)
    }

    @Test
    fun `an empty screen is not editable, because there is no assignment to edit`() {
        assertFalse(AssignmentDetailUiState().isEditable)
    }

    // ---- isEditable: both gates, each failing alone ----

    @Test
    fun `a turned-in submission is not editable however open the deadline is`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(submission = submission(status = SubmissionStatus.SUBMITTED)),
        )

        assertFalse(state.isEditable)
    }

    @Test
    fun `a draft past its deadline is not editable however editable its status is`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(dueDate = LONG_PAST, submission = submission(status = SubmissionStatus.DRAFT)),
        )

        assertFalse(state.isEditable)
    }

    @Test
    fun `late work reopens the window a draft past its deadline can still use`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(
                dueDate = LONG_PAST,
                allowLate = true,
                submission = submission(status = SubmissionStatus.DRAFT),
            ),
        )

        assertTrue(state.isEditable)
    }

    // ---- RETURNED: the teacher's return reopens it, whatever the clock says ----

    @Test
    fun `a returned submission past its deadline stays editable with late work off`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(
                dueDate = LONG_PAST,
                allowLate = false,
                submission = submission(status = SubmissionStatus.RETURNED),
            ),
            answerDraft = "Jawaban yang sudah diperbaiki",
        )

        assertTrue(state.isEditable)
        assertTrue("the resubmit is offered", state.canSubmit)
        assertTrue(state.canAddAttachment)
        assertFalse("the deadline lock is for drafts, not for a return", state.isDeadlineLocked)
    }

    @Test
    fun `a draft past its deadline with late work off stays locked`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(
                dueDate = LONG_PAST,
                allowLate = false,
                submission = submission(status = SubmissionStatus.DRAFT),
            ),
            answerDraft = "Jawaban",
        )

        assertFalse(state.isEditable)
        assertFalse(state.canSubmit)
        assertTrue(state.isDeadlineLocked)
    }

    // ---- isLateSubmit ----

    @Test
    fun `turning in a draft past its deadline is announced as late`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(
                dueDate = LONG_PAST,
                allowLate = true,
                submission = submission(status = SubmissionStatus.DRAFT),
            ),
        )

        assertTrue(state.isLateSubmit)
    }

    @Test
    fun `resubmitting a returned submission past its deadline is not announced as late`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(
                dueDate = LONG_PAST,
                submission = submission(status = SubmissionStatus.RETURNED),
            ),
        )

        assertFalse("the server keeps the returned hand-in's own lateness", state.isLateSubmit)
    }

    @Test
    fun `turning in before the deadline is not late`() {
        assertFalse(AssignmentDetailUiState(assignment = assignmentDetail()).isLateSubmit)
    }

    // ---- canSubmit ----

    @Test
    fun `a turn-in needs something to turn in`() {
        val empty = AssignmentDetailUiState(assignment = assignmentDetail())
        assertFalse("nothing typed and nothing attached", empty.canSubmit)

        assertTrue(empty.copy(answerDraft = "Jawaban saya").canSubmit)
        assertFalse("whitespace is not an answer", empty.copy(answerDraft = "   ").canSubmit)

        val withFile = AssignmentDetailUiState(
            assignment = assignmentDetail(submission = submission(attachments = listOf(attachment()))),
        )
        assertTrue("an attachment alone is enough", withFile.canSubmit)
    }

    @Test
    fun `a submit already in flight is not offered a second time`() {
        val state = AssignmentDetailUiState(assignment = assignmentDetail(), answerDraft = "Jawaban")

        assertFalse(state.copy(isSubmitting = true).canSubmit)
        assertFalse(state.copy(isUploadingAttachment = true).canSubmit)
    }

    // ---- canAddAttachment ----

    @Test
    fun `attachments stop at the limit the server enforces`() {
        val full = List(SubmissionFileType.MAX_ATTACHMENTS) { attachment(id = "attachment-$it") }
        val atLimit = AssignmentDetailUiState(
            assignment = assignmentDetail(submission = submission(attachments = full)),
        )

        assertFalse(atLimit.canAddAttachment)
        assertTrue(
            atLimit.copy(assignment = assignmentDetail(submission = submission(attachments = full.dropLast(1))))
                .canAddAttachment,
        )
    }

    @Test
    fun `an upload in flight blocks a second one`() {
        val state = AssignmentDetailUiState(assignment = assignmentDetail())

        assertTrue(state.canAddAttachment)
        assertFalse(state.copy(isUploadingAttachment = true).canAddAttachment)
    }

    @Test
    fun `a closed window takes the attach button away too`() {
        val state = AssignmentDetailUiState(assignment = assignmentDetail(dueDate = LONG_PAST))

        assertFalse(state.canAddAttachment)
    }

    // ---- canUnsubmit ----

    /**
     * Withdrawal mirrors `AssignmentDetail.canUnsubmit` exactly — SUBMITTED and before the deadline,
     * which is strictly narrower than the edit window: `allowLate` buys time to submit, not to take
     * a turn-in back.
     */
    @Test
    fun `withdrawal is offered for a turned-in submission before the deadline only`() {
        val submitted = AssignmentDetailUiState(
            assignment = assignmentDetail(submission = submission(status = SubmissionStatus.SUBMITTED)),
        )
        assertTrue(submitted.canUnsubmit)

        val late = AssignmentDetailUiState(
            assignment = assignmentDetail(
                dueDate = LONG_PAST,
                allowLate = true,
                submission = submission(status = SubmissionStatus.SUBMITTED),
            ),
        )
        assertFalse("allowLate widens submitting, never withdrawing", late.canUnsubmit)

        val graded = AssignmentDetailUiState(
            assignment = assignmentDetail(submission = submission(status = SubmissionStatus.GRADED)),
        )
        assertFalse(graded.canUnsubmit)
    }

    @Test
    fun `withdrawal is not offered while another write is in flight`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(submission = submission(status = SubmissionStatus.SUBMITTED)),
            isSubmitting = true,
        )

        assertFalse(state.canUnsubmit)
    }

    // ---- isDeadlineLocked ----

    /**
     * The one that means "still a draft, but the clock ran out" — worth saying out loud, because
     * unlike every other refusal on this screen there is nothing the student can do about it.
     */
    @Test
    fun `a draft the clock closed is called out as deadline-locked`() {
        val locked = AssignmentDetailUiState(
            assignment = assignmentDetail(dueDate = LONG_PAST, submission = submission(status = SubmissionStatus.DRAFT)),
        )

        assertTrue(locked.isDeadlineLocked)
        assertFalse(locked.isEditable)
    }

    @Test
    fun `an open draft and a turned-in submission are both not deadline-locked`() {
        assertFalse(AssignmentDetailUiState(assignment = assignmentDetail()).isDeadlineLocked)

        val submittedPastDue = AssignmentDetailUiState(
            assignment = assignmentDetail(
                dueDate = LONG_PAST,
                submission = submission(status = SubmissionStatus.SUBMITTED),
            ),
        )
        assertFalse("past due, but it was turned in — that is not being locked out", submittedPastDue.isDeadlineLocked)
    }

    @Test
    fun `attachments are read off the student's own submission`() {
        val state = AssignmentDetailUiState(
            assignment = assignmentDetail(
                attachments = listOf(attachment(id = "soal-1")),
                submission = submission(attachments = listOf(attachment(id = "jawaban-1"))),
            ),
        )

        assertEquals(listOf("jawaban-1"), state.attachments.map { it.id })
    }
}
