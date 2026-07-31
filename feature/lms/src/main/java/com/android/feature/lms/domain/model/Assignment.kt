package com.android.feature.lms.domain.model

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
    val attachments: List<LmsAttachment>,   // soal / lampiran tugas
    val submission: Submission?,             // the student's own submission, if any
)

/**
 * The student's submission for an assignment. `assignment.mySubmission` only carries the summary
 * (id/status/grade/submittedAt); [feedback] and [attachments] are filled in from
 * `GET /assignments/{id}/submissions`, which a student sees only their own row of.
 */
data class Submission(
    val id: String,
    val status: SubmissionStatus,
    val grade: Double?,
    val submittedAt: String?,
    val feedback: String? = null,
    val attachments: List<LmsAttachment> = emptyList(),
)
