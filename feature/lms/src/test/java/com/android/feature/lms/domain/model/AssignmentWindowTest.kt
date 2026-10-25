package com.android.feature.lms.domain.model

import java.time.Instant
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Guards the two deadline gates the submission screen renders from (AND-91).
 *
 * They are deliberately different rules, and the server enforces both: `allowLate` widens the window
 * for editing and turning work in, but never for taking it back — `unsubmitSubmission` throws
 * ASSIGNMENT_DEADLINE_PASSED past `dueAt` regardless. Getting that wrong would offer a student a
 * "Batalkan Pengumpulan" button that can only ever answer 400.
 */
class AssignmentWindowTest {

    private fun assignment(
        dueDate: String?,
        allowLate: Boolean,
        status: SubmissionStatus? = null,
        submittedAt: String? = null,
    ) = AssignmentDetail(
        id = "a1",
        title = "Tugas",
        instructionsHtml = "",
        dueDate = dueDate,
        points = 100,
        allowLate = allowLate,
        attachments = emptyList(),
        submission = status?.let { Submission(id = "s1", status = it, grade = null, submittedAt = submittedAt) },
    )

    private fun isoIn(days: Long): String =
        Instant.now().plus(days, ChronoUnit.DAYS).toString()

    private fun isoAgo(days: Long): String =
        Instant.now().minus(days, ChronoUnit.DAYS).toString()

    @Test
    fun `an assignment with no deadline is never past due`() {
        val open = assignment(dueDate = null, allowLate = false)

        assertEquals(false, open.isPastDue)
        assertEquals(true, open.isOpenForSubmission)
    }

    @Test
    fun `a future deadline keeps the window open regardless of allowLate`() {
        assertEquals(true, assignment(isoIn(2), allowLate = false).isOpenForSubmission)
        assertEquals(false, assignment(isoIn(2), allowLate = false).isPastDue)
    }

    @Test
    fun `past the deadline only an assignment accepting late work stays editable`() {
        assertEquals(false, assignment(isoAgo(1), allowLate = false).isOpenForSubmission)
        assertEquals(false, assignment(isoAgo(1), allowLate = false, status = SubmissionStatus.DRAFT).isOpenForSubmission)
        assertEquals(true, assignment(isoAgo(1), allowLate = true).isOpenForSubmission)
        assertEquals(true, assignment(isoAgo(1), allowLate = true).isPastDue)
    }

    /** SG-237: a teacher's return reopens that one submission, so the deadline no longer closes it. */
    @Test
    fun `a returned submission stays open past the deadline with late work off`() {
        val returned = assignment(isoAgo(3), allowLate = false, status = SubmissionStatus.RETURNED)

        assertEquals(true, returned.isPastDue)
        assertEquals(true, returned.isOpenForSubmission)
    }

    // ---- isOverdue: what a hand-in made now is stored as ----

    @Test
    fun `work still to be handed in is overdue once the deadline has passed`() {
        assertEquals(true, assignment(isoAgo(1), allowLate = true, status = SubmissionStatus.DRAFT).isOverdue)
        assertEquals(true, assignment(isoAgo(1), allowLate = true).isOverdue)
        assertEquals(false, assignment(isoIn(1), allowLate = true, status = SubmissionStatus.DRAFT).isOverdue)
        assertEquals(false, assignment(dueDate = null, allowLate = false).isOverdue)
    }

    /**
     * The server stores a resubmit LATE only when the hand-in the teacher returned was itself late,
     * and a return leaves that hand-in's time in `submittedAt`.
     */
    @Test
    fun `a returned submission is overdue only when the returned hand-in was late`() {
        val late = assignment(isoAgo(3), allowLate = false, status = SubmissionStatus.RETURNED, submittedAt = isoAgo(2))
        val onTime = assignment(isoAgo(3), allowLate = false, status = SubmissionStatus.RETURNED, submittedAt = isoAgo(4))

        assertEquals(true, late.isOverdue)
        assertEquals(false, onTime.isOverdue)
    }

    @Test
    fun `a returned submission with no hand-in time is not overdue`() {
        assertEquals(false, assignment(isoAgo(3), allowLate = false, status = SubmissionStatus.RETURNED).isOverdue)
        assertEquals(
            "an unreadable time leaves the server the final say",
            false,
            assignment(isoAgo(3), allowLate = false, status = SubmissionStatus.RETURNED, submittedAt = "kemarin").isOverdue,
        )
    }

    @Test
    fun `a list item reads overdue by the same rule`() {
        fun item(status: SubmissionStatus, submittedAt: String?) = Assignment(
            id = "a1", title = "Tugas", dueDate = isoAgo(3), points = 100,
            status = status, topicId = null, order = 0, submittedAt = submittedAt,
        )

        assertEquals(true, item(SubmissionStatus.NOT_SUBMITTED, null).isOverdue)
        assertEquals(false, item(SubmissionStatus.RETURNED, isoAgo(4)).isOverdue)
        assertEquals(true, item(SubmissionStatus.RETURNED, isoAgo(2)).isOverdue)
    }

    @Test
    fun `withdrawal is offered only for a SUBMITTED turn-in before the deadline`() {
        assertEquals(
            true,
            assignment(isoIn(1), allowLate = false, status = SubmissionStatus.SUBMITTED).canUnsubmit,
        )
        // Past due closes withdrawal even when late submissions are still accepted.
        assertEquals(
            false,
            assignment(isoAgo(1), allowLate = true, status = SubmissionStatus.SUBMITTED).canUnsubmit,
        )
        for (status in listOf(
            SubmissionStatus.DRAFT,
            SubmissionStatus.LATE,
            SubmissionStatus.GRADED,
            SubmissionStatus.RETURNED,
            SubmissionStatus.NOT_SUBMITTED,
        )) {
            assertEquals(
                "status $status must not offer withdrawal",
                false,
                assignment(isoIn(1), allowLate = false, status = status).canUnsubmit,
            )
        }
        assertEquals(false, assignment(isoIn(1), allowLate = false, status = null).canUnsubmit)
    }

    /** An unparseable deadline must not lock a student out — the server still has the final say. */
    @Test
    fun `an unreadable deadline degrades to open`() {
        val broken = assignment(dueDate = "besok siang", allowLate = false)

        assertEquals(false, broken.isPastDue)
        assertEquals(true, broken.isOpenForSubmission)
        assertEquals(false, broken.isOverdue)
    }

    @Test
    fun `a submission with neither text nor attachments is empty`() {
        val blank = Submission(id = "s1", status = SubmissionStatus.DRAFT, grade = null, submittedAt = null)

        assertEquals(true, blank.isEmpty)
        assertEquals(false, blank.copy(textContent = "<p>halo</p>").isEmpty)
        assertEquals(
            false,
            blank.copy(
                attachments = listOf(
                    LmsAttachment(id = "att1", name = "a.pdf", url = "u", kind = AttachmentKind.FILE, mimeType = ""),
                ),
            ).isEmpty,
        )
    }
}
