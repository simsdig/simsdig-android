package com.android.feature.lms.data.remote.dto

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName

/*
 * Item DTOs for the LMS. Field names are BEST-EFFORT (the OpenAPI leaf schemas were not available)
 * and every field is nullable — finalize against the live API during integration. All null-coalescing
 * happens in LmsMappers, so UI/domain never see nulls.
 */

data class CourseDto(
    @SerializedName("id") val id: String? = null,
    // API sends the course name as `title`; `name` kept as a fallback.
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("subject") @JsonAdapter(SubjectNameDeserializer::class) val subject: String? = null,
    @SerializedName("subjectName") val subjectName: String? = null,
    // Rombel arrives as a `class { name, grade, academicYear }` object; flat fields kept as fallbacks.
    @SerializedName("class") val clazz: CourseClassDto? = null,
    @SerializedName("className") val className: String? = null,
    @SerializedName("rombel") val rombel: String? = null,
    // Teacher arrives as `owner { name, image }`; flat fields kept as fallbacks.
    @SerializedName("owner") val owner: CourseOwnerDto? = null,
    @SerializedName("teacherName") val teacherName: String? = null,
    @SerializedName("ownerName") val ownerName: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
    @SerializedName("coverImage") val coverImage: String? = null,
    // Counts arrive as a `counts { materials, assignments, ... }` object; flat fields kept as fallbacks.
    @SerializedName("counts") val counts: CourseCountsDto? = null,
    @SerializedName("materialCount") val materialCount: Int? = null,
    @SerializedName("assignmentCount") val assignmentCount: Int? = null,
    // The requesting student's progress across visible classwork.
    @SerializedName("myProgress") val myProgress: CourseProgressDto? = null,
    @SerializedName("description") val description: String? = null,
)

data class CourseClassDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
)

data class CourseOwnerDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("image") val image: String? = null,
)

data class CourseCountsDto(
    @SerializedName("students") val students: Int? = null,
    @SerializedName("materials") val materials: Int? = null,
    @SerializedName("quizzes") val quizzes: Int? = null,
    @SerializedName("assignments") val assignments: Int? = null,
)

data class CourseProgressDto(
    @SerializedName("completed") val completed: Int? = null,
    @SerializedName("total") val total: Int? = null,
)

/**
 * A material from the course materials list. Carries both the list-item fields AND the full
 * content/attachments, because the backend has no single-material GET — detail is picked from this
 * list by id (see LmsRepositoryImpl.getMaterialDetail). Content field names are best-effort; confirm
 * against a live `/courses/{courseId}/materials` response.
 */
data class MaterialDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("type") val type: String? = null,
    // Confirmed against the OpenAPI schema (courses/{id}/materials): topicId nullable, order always
    // present, DB-ordered [order asc, createdAt asc]. There is no topicName field on this endpoint —
    // a topic's title only comes from GET /courses/{id}/topics.
    @SerializedName("topicId") val topicId: String? = null,
    @SerializedName("order") val order: Int? = null,
    @SerializedName("completed") val completed: Boolean? = null,
    @SerializedName("isCompleted") val isCompleted: Boolean? = null,
    // Detail fields (best-effort names)
    @SerializedName("content") val content: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("html") val html: String? = null,
    @SerializedName("description") val description: String? = null,
    // The material's own payload, required by the OpenAPI `material` schema. `fileUrl` is the
    // uploaded PDF/audio/video; `linkUrl` is the meeting URL for MEET_LINK, or the YouTube URL for a
    // VIDEO sourced from YouTube instead of an upload.
    @SerializedName("fileUrl") val fileUrl: String? = null,
    @SerializedName("fileName") val fileName: String? = null,
    @SerializedName("linkUrl") val linkUrl: String? = null,
    @SerializedName("attachments") val attachments: List<AttachmentDto>? = null,
    @SerializedName("authorName") val authorName: String? = null,
    @SerializedName("createdAt") val createdAt: String? = null,
)

data class AttachmentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("fileName") val fileName: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("fileUrl") val fileUrl: String? = null,
    @SerializedName("type") val type: String? = null,
    // `material-attachment` / `assignment-attachment` / `submission-attachment` all carry a
    // FILE|LINK `kind` instead of `type`, and a LINK's target in `linkUrl` rather than `fileUrl`.
    @SerializedName("kind") val kind: String? = null,
    @SerializedName("linkUrl") val linkUrl: String? = null,
    // Decides whether a FILE can be previewed in-app (PDF) or has to be opened externally.
    @SerializedName("mimeType") val mimeType: String? = null,
    @SerializedName("fileSize") val fileSize: Long? = null,
)

data class AssignmentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    // Confirmed against the OpenAPI schema (`assignment`): the API sends `dueAt`; `dueDate`/`deadline`
    // kept as fallbacks only (never actually sent, but harmless to check).
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("dueDate") val dueDate: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("points") val points: Int? = null,
    @SerializedName("maxPoints") val maxPoints: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("submissionStatus") val submissionStatus: String? = null,
    // Confirmed against the OpenAPI schema (courses/{id}/assignments): topicId nullable, order always
    // present, DB-ordered [order asc, createdAt desc]. No topicName field — same as materials.
    @SerializedName("topicId") val topicId: String? = null,
    @SerializedName("order") val order: Int? = null,
    // The caller's own submission summary — the ONLY source of the student's turn-in state here.
    // `status` above is the assignment's own lifecycle (PUBLISHED|CLOSED), never a submission status.
    @SerializedName("mySubmission") val mySubmission: SubmissionSummaryDto? = null,
)

/** A course topic ("Bab") — `GET /api/courses/{id}/topics`. Titles for classwork's topicId groups. */
data class TopicDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("order") val order: Int? = null,
)

// ---- Classwork reorder (PATCH /courses/{id}/classwork/reorder) ----

/** Body is `{items:[...]}`, not a bare array — confirmed against the OpenAPI schema. */
data class ReorderClassworkRequestDto(
    @SerializedName("items") val items: List<ReorderClassworkItemDto>,
)

/** `kind` is UPPERCASE ("MATERIAL"|"ASSIGNMENT"|...); `topicId` is ignored server-side for "TOPIC". */
data class ReorderClassworkItemDto(
    @SerializedName("kind") val kind: String,
    @SerializedName("id") val id: String,
    @SerializedName("order") val order: Int,
    @SerializedName("topicId") val topicId: String? = null,
)

data class AssignmentDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("instructions") val instructions: String? = null,
    @SerializedName("description") val description: String? = null,
    // Confirmed against the OpenAPI schema (`assignment-detail` extends `assignment`): the API sends
    // `dueAt`; `dueDate`/`deadline` kept as fallbacks only (never actually sent, but harmless to check).
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("dueDate") val dueDate: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("points") val points: Int? = null,
    @SerializedName("maxPoints") val maxPoints: Int? = null,
    // Required on the `assignment` schema. It widens the submit window past `dueAt` (the turn-in is
    // then marked LATE) and keeps the draft editable — but never re-opens withdrawal, which the
    // server closes at `dueAt` regardless. Absent → false, the stricter reading.
    @SerializedName("allowLate") val allowLate: Boolean? = null,
    @SerializedName("attachments") val attachments: List<AttachmentDto>? = null,
    // The `assignment` schema (inherited by `assignment-detail`) names this `mySubmission`;
    // `submission` never arrives and is kept only as a harmless fallback.
    @SerializedName("mySubmission") val mySubmission: SubmissionSummaryDto? = null,
    @SerializedName("submission") val submission: SubmissionSummaryDto? = null,
)

/**
 * The caller's own submission as embedded in an `assignment` — a summary only: `{ id, status,
 * score, submittedAt }`. No feedback, no attachments; those live on the full `assignment-submission`
 * returned by `GET /assignments/{id}/submissions` ([AssignmentSubmissionDto]).
 */
data class SubmissionSummaryDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("score") val score: Double? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
)

/** Full `assignment-submission`: the create/roster shape, with feedback and attachments. */
data class AssignmentSubmissionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("assignmentId") val assignmentId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("textContent") val textContent: String? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
    @SerializedName("score") val score: Double? = null,
    @SerializedName("feedback") val feedback: String? = null,
    @SerializedName("gradedAt") val gradedAt: String? = null,
    @SerializedName("attachments") val attachments: List<AttachmentDto>? = null,
)

/**
 * One row of `GET /assignments/{id}/submissions`. Teachers get the whole roster (one entry per
 * student); a student gets a single entry — their own — with `student` null.
 */
data class AssignmentRosterEntryDto(
    @SerializedName("student") val student: CourseOwnerDto? = null,
    @SerializedName("submission") val submission: AssignmentSubmissionDto? = null,
)
