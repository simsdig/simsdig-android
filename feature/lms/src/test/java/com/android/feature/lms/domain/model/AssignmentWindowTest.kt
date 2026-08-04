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
    ) = AssignmentDetail(
        id = "a1",
        title = "Tugas",
        instructionsHtml = "",
        dueDate = dueDate,
        points = 100,
        allowLate = allowLate,
        attachments = emptyList(),
        submission = status?.let { Submission(id = "s1", status = it, grade = null, submittedAt = null) },
    )

    private fun isoIn(days: Long): String =
        Instant.now().plus(days, ChronoUnit.DAYS).toString()

    private fun isoAgo(days: Long): String =
        Instant.now().minus(days, ChronoUnit.DAYS).toString()

    @Test
    fun `an assignment with no deadline is never past due`() {
        val open = assignment(dueDate = null, allowLate = false)

        assertEquals(false, open.isPastDue)
        assertEquals(true, open.isWindowOpen)
    }

    @Test
    fun `a future deadline keeps the window open regardless of allowLate`() {
        assertEquals(true, assignment(isoIn(2), allowLate = false).isWindowOpen)
        assertEquals(false, assignment(isoIn(2), allowLate = false).isPastDue)
    }

    @Test
    fun `past the deadline only an assignment accepting late work stays editable`() {
        assertEquals(false, assignment(isoAgo(1), allowLate = false).isWindowOpen)
        assertEquals(true, assignment(isoAgo(1), allowLate = true).isWindowOpen)
        assertEquals(true, assignment(isoAgo(1), allowLate = true).isPastDue)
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
        assertEquals(true, broken.isWindowOpen)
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
