package com.android.feature.lms.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/** Mirrors the server enum DRAFT|SUBMITTED|LATE|GRADED|RETURNED, plus a local "never started". */
enum class SubmissionStatus {
    NOT_SUBMITTED, DRAFT, SUBMITTED, LATE, GRADED, RETURNED;

    /**
     * Whether the student may still attach work. The backend only accepts attachments (and a
     * submit) while the submission is DRAFT or RETURNED — anything else answers 400.
     */
    val isEditable: Boolean
        get() = this == NOT_SUBMITTED || this == DRAFT || this == RETURNED

    companion object {
        fun fromString(value: String?): SubmissionStatus = when (value?.uppercase()) {
            "DRAFT" -> DRAFT
            "SUBMITTED", "TURNED_IN" -> SUBMITTED
            "LATE" -> LATE
            "GRADED" -> GRADED
            "RETURNED" -> RETURNED
            else -> NOT_SUBMITTED
        }
    }
}

/** Assignment (tugas) list-item within a course. */
data class Assignment(
    val id: String,
    val title: String,
    val dueDate: String?,       // ISO-8601; formatted in UI
    val points: Int?,
    val status: SubmissionStatus,
    val topicId: String?,   // null = ungrouped ("#") feed; resolved to a title via the course's Topic list
    val order: Int,         // sequence within its topic (or the ungrouped feed) — not a global course order
)

data class AssignmentDetail(
    val id: String,
    val title: String,
    val instructionsHtml: String,
    val dueDate: String?,
    val points: Int?,
    val allowLate: Boolean,
    val attachments: List<LmsAttachment>,   // soal / lampiran tugas
    val submission: Submission?,             // the student's own submission, if any
) {
    /** Past `dueAt`. No deadline at all means never past due. */
    val isPastDue: Boolean
        get() = dueDate?.let { isDeadlinePassed(it) } ?: false

    /**
     * Whether the draft may still be edited (answer text, attachments) and turned in. Mirrors the
     * server's `assertDeadlineOpen`: past the deadline, only an assignment that accepts late work
     * stays open.
     */
    val isWindowOpen: Boolean
        get() = !isPastDue || allowLate

    /**
     * Whether a turn-in may be withdrawn back to DRAFT. Strictly narrower than [isWindowOpen]: the
     * server allows it for SUBMITTED only — never LATE (which is past due by definition), never once
     * graded or returned — and closes it at `dueAt` even when late submissions are accepted.
     */
    val canUnsubmit: Boolean
        get() = submission?.status == SubmissionStatus.SUBMITTED && !isPastDue
}

/**
 * The student's submission for an assignment. `assignment.mySubmission` only carries the summary
 * (id/status/grade/submittedAt); [textContent], [feedback] and [attachments] are filled in from
 * `GET /assignments/{id}/submissions`, which a student sees only their own row of.
 */
data class Submission(
    val id: String,
    val status: SubmissionStatus,
    val grade: Double?,
    val submittedAt: String?,
    /** The written answer, as sanitized HTML — the server rejects nothing else on the way back in. */
    val textContent: String? = null,
    val feedback: String? = null,
    val attachments: List<LmsAttachment> = emptyList(),
) {
    /** Nothing to turn in yet — the submit button has no work to send. */
    val isEmpty: Boolean
        get() = textContent.isNullOrBlank() && attachments.isEmpty()
}

/**
 * Whether an ISO-8601 deadline is already in the past. `dueAt` arrives as a UTC timestamp, so the
 * comparison is instant-precise; the offset-less and date-only forms are only tolerated so an
 * unexpected shape degrades to "not past due" (letting the server have the final say) rather than
 * locking the student out of a still-open assignment.
 */
private fun isDeadlinePassed(raw: String): Boolean {
    val deadline = runCatching { OffsetDateTime.parse(raw).toInstant() }
        .recoverCatching { LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant() }
        // A bare date is due at the end of that day, which is how "tenggat 5 Agustus" reads.
        .recoverCatching { LocalDate.parse(raw).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant() }
        .getOrNull() ?: return false
    return Instant.now().isAfter(deadline)
}
