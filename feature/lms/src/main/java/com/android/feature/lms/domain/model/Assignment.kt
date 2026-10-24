package com.android.feature.lms.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

enum class SubmissionStatus {
    NOT_SUBMITTED, DRAFT, SUBMITTED, LATE, GRADED, RETURNED;

    // The backend answers 400 to attachments and submit outside DRAFT or RETURNED.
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

data class Assignment(
    val id: String,
    val title: String,
    val dueDate: String?,
    val points: Int?,
    val status: SubmissionStatus,
    val topicId: String?,
    val order: Int,
    /** A return leaves it set. */
    val submittedAt: String? = null,
) {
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
    val attachments: List<LmsAttachment>,
    val submission: Submission?,
    /** Null on an individual assignment. */
    val groupSetName: String? = null,
    /** The caller's group off their roster row; null when they are in no group of the set. */
    val group: AssignmentGroup? = null,
    // Without the row a null [group] could just be a failed read, not "in no group".
    val hasOwnRosterRow: Boolean = false,
) {
    val isGroupAssignment: Boolean
        get() = groupSetName != null

    // The submission's own group wins: once handed in it lists who the hand-in credits, and a
    // submit or withdraw refreshes it without a reload.
    val ownGroup: AssignmentGroup?
        get() = submission?.group ?: group

    /** A member in no group of the set hands in alone, as on an individual assignment. */
    val isWorkingAlone: Boolean
        get() = isGroupAssignment && hasOwnRosterRow && ownGroup == null

    val isPastDue: Boolean
        get() = dueDate?.let { isDeadlinePassed(it) } ?: false

    // Mirrors the server's `resolveSubmissionWindow` (SG-237): a return reopens that submission
    // whatever the deadline says. The status gate is [SubmissionStatus.isEditable], separate.
    val isOpenForSubmission: Boolean
        get() = submission?.status == SubmissionStatus.RETURNED || !isPastDue || allowLate

    val isOverdue: Boolean
        get() = isLateAgainstDeadline(
            dueDate = dueDate,
            status = submission?.status ?: SubmissionStatus.NOT_SUBMITTED,
            submittedAt = submission?.submittedAt,
        )

    // Narrower than [isOpenForSubmission]: SUBMITTED only, and closed at `dueAt` even with allowLate.
    val canUnsubmit: Boolean
        get() = submission?.status == SubmissionStatus.SUBMITTED && !isPastDue
}

data class Submission(
    val id: String,
    val status: SubmissionStatus,
    val grade: Double?,
    val submittedAt: String?,
    val textContent: String? = null,
    val feedback: String? = null,
    val attachments: List<LmsAttachment> = emptyList(),
    /** Set on a group submission only. */
    val group: AssignmentGroup? = null,
    /** The member who handed a group submission in last; null on an individual one. */
    val submittedByName: String? = null,
) {
    val isEmpty: Boolean
        get() = textContent.isNullOrBlank() && attachments.isEmpty()
}

data class AssignmentGroup(
    val id: String,
    val name: String,
    val members: List<GroupMember>,
)

data class GroupMember(
    val id: String,
    val name: String,
    val imageUrl: String,
)

// Mirrors the server's submit. A RETURNED submission keeps the lateness of the returned hand-in
// (its [submittedAt] after [dueDate]). An unreadable date reads as not late: the server decides.
internal fun isLateAgainstDeadline(dueDate: String?, status: SubmissionStatus, submittedAt: String?): Boolean {
    val deadline = dueDate?.let(::parseDeadline) ?: return false
    if (status != SubmissionStatus.RETURNED) return Instant.now().isAfter(deadline)
    val handedIn = submittedAt?.let(::parseTimestamp) ?: return false
    return handedIn.isAfter(deadline)
}

// The offset-less and date-only forms degrade to "not past due" instead of locking the student out.
private fun isDeadlinePassed(raw: String): Boolean {
    val deadline = parseDeadline(raw) ?: return false
    return Instant.now().isAfter(deadline)
}

private fun parseDeadline(raw: String): Instant? =
    parseTimestamp(raw)
        // A bare date is due at the end of that day.
        ?: runCatching { LocalDate.parse(raw).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant() }.getOrNull()

private fun parseTimestamp(raw: String): Instant? =
    runCatching { OffsetDateTime.parse(raw).toInstant() }
        .recoverCatching { LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant() }
        .getOrNull()
