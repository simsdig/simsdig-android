package com.android.feature.lms.data.remote.dto

import com.google.gson.annotations.SerializedName

data class TeacherCourseDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("coverImage") val coverImage: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
    @SerializedName("subject") val subject: SubjectRefDto? = null,
    @SerializedName("class") val clazz: ClassRefDto? = null,
    @SerializedName("owner") val owner: TeacherOwnerDto? = null,
    @SerializedName("isOwned") val isOwned: Boolean? = null,
    @SerializedName("isCoTeacher") val isCoTeacher: Boolean? = null,
    @SerializedName("counts") val counts: TeacherCourseCountsDto? = null,
    @SerializedName("teachers") val teachers: List<CourseTeacherDto>? = null,
    @SerializedName("archivedAt") val archivedAt: String? = null,
    @SerializedName("requestNote") val requestNote: String? = null,
    @SerializedName("rejectionReason") val rejectionReason: String? = null,
    @SerializedName("reviewedAt") val reviewedAt: String? = null,
)

data class UpdateCourseRequestDto(
    @SerializedName("description") val description: String? = null,
    @SerializedName("coverImage") val coverImage: String? = null,
)

data class CourseActionRequestDto(
    @SerializedName("action") val action: String,
)

data class SubjectRefDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("code") val code: String? = null,
)

data class ClassRefDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
)

data class TeacherOwnerDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("image") val image: String? = null,
)

data class TeacherCourseCountsDto(
    @SerializedName("students") val students: Int? = null,
    @SerializedName("materials") val materials: Int? = null,
    @SerializedName("quizzes") val quizzes: Int? = null,
    @SerializedName("assignments") val assignments: Int? = null,
)

data class CourseTeacherDto(
    @SerializedName("teacherId") val teacherId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("image") val image: String? = null,
    @SerializedName("isOwner") val isOwner: Boolean? = null,
    @SerializedName("addedAt") val addedAt: String? = null,
)

data class CourseMemberDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("nisn") val nisn: String? = null,
    @SerializedName("nipd") val nipd: String? = null,
    @SerializedName("image") val image: String? = null,
    @SerializedName("rombel") val rombel: String? = null,
)

data class StudentRefDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("nisn") val nisn: String? = null,
    @SerializedName("image") val image: String? = null,
)

data class TeacherCourseProgressDto(
    @SerializedName("totals") val totals: ProgressTotalsDto? = null,
    @SerializedName("rows") val rows: List<ProgressRowDto>? = null,
)

data class ProgressTotalsDto(
    @SerializedName("materials") val materials: Int? = null,
    @SerializedName("quizzes") val quizzes: Int? = null,
    @SerializedName("assignments") val assignments: Int? = null,
)

data class ProgressRowDto(
    // The live API sends `member`, not the documented `student`; `student` stays as a fallback.
    @SerializedName("member") val member: StudentRefDto? = null,
    @SerializedName("student") val student: StudentRefDto? = null,
    @SerializedName("materialsCompleted") val materialsCompleted: Int? = null,
    @SerializedName("quizzesCompleted") val quizzesCompleted: Int? = null,
    @SerializedName("assignmentsSubmitted") val assignmentsSubmitted: Int? = null,
    @SerializedName("progress") val progress: Int? = null,
)

data class GradebookDto(
    @SerializedName("items") val items: List<GradebookItemDto>? = null,
    @SerializedName("rows") val rows: List<GradebookRowDto>? = null,
)

data class GradebookItemDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("kind") val kind: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("maxScore") val maxScore: Int? = null,
    // Absent on an older server (web SG-240).
    @SerializedName("label") val label: String? = null,
)

data class GradebookRowDto(
    @SerializedName("member") val member: StudentRefDto? = null,
    @SerializedName("student") val student: StudentRefDto? = null,
    @SerializedName("scores") val scores: List<GradebookScoreDto>? = null,
    @SerializedName("average") val average: Double? = null,
)

data class GradebookScoreDto(
    @SerializedName("itemId") val itemId: String? = null,
    @SerializedName("score") val score: Int? = null,
    // True when the 0 is the server's auto-zero for a missed hand-in (web SG-239).
    @SerializedName("missing") val missing: Boolean? = null,
)
