package com.android.feature.lms.data.remote.dto

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName

data class CourseDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("subject") @JsonAdapter(SubjectNameDeserializer::class) val subject: String? = null,
    @SerializedName("subjectName") val subjectName: String? = null,
    @SerializedName("class") val clazz: CourseClassDto? = null,
    @SerializedName("className") val className: String? = null,
    @SerializedName("rombel") val rombel: String? = null,
    @SerializedName("owner") val owner: CourseOwnerDto? = null,
    @SerializedName("teacherName") val teacherName: String? = null,
    @SerializedName("ownerName") val ownerName: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
    @SerializedName("coverImage") val coverImage: String? = null,
    @SerializedName("counts") val counts: CourseCountsDto? = null,
    @SerializedName("materialCount") val materialCount: Int? = null,
    @SerializedName("assignmentCount") val assignmentCount: Int? = null,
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

// Carries the full content too: the backend has no single-material GET (see getMaterialDetail).
data class MaterialDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("type") val type: String? = null,
    // No topicName here: a topic's title only comes from GET /courses/{id}/topics.
    @SerializedName("topicId") val topicId: String? = null,
    @SerializedName("order") val order: Int? = null,
    @SerializedName("completed") val completed: Boolean? = null,
    @SerializedName("isCompleted") val isCompleted: Boolean? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("html") val html: String? = null,
    @SerializedName("description") val description: String? = null,
    // `linkUrl` is the meeting URL for MEET_LINK, or the YouTube URL for a YouTube VIDEO.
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
    // Attachment schemas send FILE|LINK `kind` instead of `type`, and a LINK's target in `linkUrl`.
    @SerializedName("kind") val kind: String? = null,
    @SerializedName("linkUrl") val linkUrl: String? = null,
    @SerializedName("mimeType") val mimeType: String? = null,
    @SerializedName("fileSize") val fileSize: Long? = null,
)

data class AssignmentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("dueDate") val dueDate: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("points") val points: Int? = null,
    @SerializedName("maxPoints") val maxPoints: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("submissionStatus") val submissionStatus: String? = null,
    @SerializedName("topicId") val topicId: String? = null,
    @SerializedName("order") val order: Int? = null,
    // The only source of the turn-in state; `status` above is the assignment lifecycle.
    @SerializedName("mySubmission") val mySubmission: SubmissionSummaryDto? = null,
)

data class TopicDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("order") val order: Int? = null,
)

// The body is `{items:[...]}`, not a bare array.
data class ReorderClassworkRequestDto(
    @SerializedName("items") val items: List<ReorderClassworkItemDto>,
)

// `kind` must be UPPERCASE; the server ignores `topicId` for "TOPIC".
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
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("dueDate") val dueDate: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("points") val points: Int? = null,
    @SerializedName("maxPoints") val maxPoints: Int? = null,
    // Absent means false, the stricter reading. Never re-opens withdrawal, which closes at `dueAt`.
    @SerializedName("allowLate") val allowLate: Boolean? = null,
    @SerializedName("attachments") val attachments: List<AttachmentDto>? = null,
    @SerializedName("mySubmission") val mySubmission: SubmissionSummaryDto? = null,
    @SerializedName("submission") val submission: SubmissionSummaryDto? = null,
    // Null on an individual assignment, and absent on a backend from before SG-250.
    @SerializedName("groupSet") val groupSet: GroupSetDto? = null,
)

data class GroupSetDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
)

// On a submission, `members` are who a handed-in one credits, and the group's current members before
// that. A quiz's `myGroup` lists who is in the group now.
data class CourseGroupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("members") val members: List<CourseOwnerDto>? = null,
)

// Summary only; feedback and attachments live on [AssignmentSubmissionDto].
data class SubmissionSummaryDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("score") val score: Double? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
)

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
    // Set on a group submission only; `submittedBy` only once it is handed in.
    @SerializedName("group") val group: CourseGroupDto? = null,
    @SerializedName("submittedBy") val submittedBy: CourseOwnerDto? = null,
)

// A student gets a single entry, their own, with `member` null. On a group assignment it carries
// their `group` even before anybody started, which is when `submission` is null.
data class AssignmentRosterEntryDto(
    @SerializedName("student") val student: CourseOwnerDto? = null,
    @SerializedName("group") val group: CourseGroupDto? = null,
    @SerializedName("submission") val submission: AssignmentSubmissionDto? = null,
)
