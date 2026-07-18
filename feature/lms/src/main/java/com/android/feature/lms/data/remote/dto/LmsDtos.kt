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
    @SerializedName("topicName") val topicName: String? = null,
    @SerializedName("topic") val topic: String? = null,
    @SerializedName("completed") val completed: Boolean? = null,
    @SerializedName("isCompleted") val isCompleted: Boolean? = null,
    // Detail fields (best-effort names)
    @SerializedName("content") val content: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("html") val html: String? = null,
    @SerializedName("description") val description: String? = null,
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
)

data class AssignmentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("dueDate") val dueDate: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("points") val points: Int? = null,
    @SerializedName("maxPoints") val maxPoints: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("submissionStatus") val submissionStatus: String? = null,
    // Speculative, like the rest of this file: if the endpoint omits it the Forum feed orders this
    // assignment by dueDate instead. Confirm against a live /courses/{id}/assignments response.
    @SerializedName("createdAt") val createdAt: String? = null,
)

data class AssignmentDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("instructions") val instructions: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("dueDate") val dueDate: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("points") val points: Int? = null,
    @SerializedName("maxPoints") val maxPoints: Int? = null,
    @SerializedName("attachments") val attachments: List<AttachmentDto>? = null,
    @SerializedName("submission") val submission: SubmissionDto? = null,
)

data class SubmissionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("grade") val grade: Double? = null,
    @SerializedName("score") val score: Double? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
    @SerializedName("gradedAt") val gradedAt: String? = null,
    @SerializedName("attachments") val attachments: List<AttachmentDto>? = null,
)
