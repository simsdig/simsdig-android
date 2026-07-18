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
    /**
     * ISO-8601 posted date, used to order the Forum feed.
     *
     * SPECULATIVE: unlike materials, the assignments endpoint is not confirmed to send this. When
     * null the feed falls back to [dueDate] for ordering and labels the post accordingly, so the
     * screen stays honest about which date it is showing.
     */
    val createdAt: String? = null,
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
