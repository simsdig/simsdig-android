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
    /** When the student's own hand-in was last turned in, off `mySubmission`. A return leaves it set. */
    val submittedAt: String? = null,
) {
    /** What the deadline label reads as missed. See [isLateAgainstDeadline]. */
    val isOverdue: Boolean
        get() = isLateAgainstDeadline(dueDate, status, submittedAt)
}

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
     * Whether the student's work may still be edited (answer text, attachments) and turned in, as far
     * as the clock goes. Mirrors the server's `resolveSubmissionWindow`, which `assertDeadlineOpen`
     * and submit both read (SG-237): a teacher's return reopens that one submission whatever the
     * deadline says, otherwise past the deadline only an assignment that accepts late work stays open.
     * The status gate (DRAFT/RETURNED only) is [SubmissionStatus.isEditable], checked separately.
     */
    val isOpenForSubmission: Boolean
        get() = submission?.status == SubmissionStatus.RETURNED || !isPastDue || allowLate

    /**
     * Whether a hand-in made now counts as late, and what the deadline label reads as missed.
     * See [isLateAgainstDeadline].
     */
    val isOverdue: Boolean
        get() = isLateAgainstDeadline(
            dueDate = dueDate,
            status = submission?.status ?: SubmissionStatus.NOT_SUBMITTED,
            submittedAt = submission?.submittedAt,
        )

    /**
     * Whether a turn-in may be withdrawn back to DRAFT. Strictly narrower than [isOpenForSubmission]: the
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
 * Whether a hand-in in [status] counts as late against [dueDate], the way the server's submit decides
 * it. Past the deadline it is late, with one exception: a teacher's return reopens the submission,
 * and the resubmit keeps only the lateness of the hand-in that was returned. The return leaves that
 * hand-in's time in [submittedAt], so a RETURNED submission is late only when [submittedAt] is after
 * [dueDate]. An unreadable date on either side reads as not late, leaving the server the final say.
 */
internal fun isLateAgainstDeadline(dueDate: String?, status: SubmissionStatus, submittedAt: String?): Boolean {
    val deadline = dueDate?.let(::parseDeadline) ?: return false
    if (status != SubmissionStatus.RETURNED) return Instant.now().isAfter(deadline)
    val handedIn = submittedAt?.let(::parseTimestamp) ?: return false
    return handedIn.isAfter(deadline)
}

/**
 * Whether an ISO-8601 deadline is already in the past. `dueAt` arrives as a UTC timestamp, so the
 * comparison is instant-precise; the offset-less and date-only forms are only tolerated so an
 * unexpected shape degrades to "not past due" (letting the server have the final say) rather than
 * locking the student out of a still-open assignment.
 */
private fun isDeadlinePassed(raw: String): Boolean {
    val deadline = parseDeadline(raw) ?: return false
    return Instant.now().isAfter(deadline)
}

private fun parseDeadline(raw: String): Instant? =
    parseTimestamp(raw)
        // A bare date is due at the end of that day, which is how "tenggat 5 Agustus" reads.
        ?: runCatching { LocalDate.parse(raw).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant() }.getOrNull()

private fun parseTimestamp(raw: String): Instant? =
    runCatching { OffsetDateTime.parse(raw).toInstant() }
        .recoverCatching { LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant() }
        .getOrNull()
