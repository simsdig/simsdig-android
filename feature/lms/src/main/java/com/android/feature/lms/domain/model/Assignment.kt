package com.android.feature.lms.domain.model

enum class SubmissionStatus {
    NOT_SUBMITTED, DRAFT, SUBMITTED, GRADED, RETURNED;

    companion object {
        fun fromString(value: String?): SubmissionStatus = when (value?.uppercase()) {
            "DRAFT" -> DRAFT
            "SUBMITTED", "TURNED_IN" -> SUBMITTED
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

/** The student's submission for an assignment. */
data class Submission(
    val id: String,
    val status: SubmissionStatus,
    val grade: Double?,
    val submittedAt: String?,
    val attachments: List<LmsAttachment>,
)
