package com.android.feature.classroster.data.remote.dto

import com.google.gson.annotations.SerializedName

data class HomeRoomTeacherDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
)

data class ClassDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
    @SerializedName("homeRoomTeacher") val homeRoomTeacher: HomeRoomTeacherDto? = null,
    @SerializedName("studentsCount") val studentsCount: Int? = null,
    @SerializedName("subjectsCount") val subjectsCount: Int? = null,
)

data class RosterStudentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("nisn") val nisn: String? = null,
    @SerializedName("nipd") val nipd: String? = null,
    @SerializedName("enrollmentType") val enrollmentType: String? = null,
    @SerializedName("enrollmentStatus") val enrollmentStatus: String? = null,
)

data class ClassDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
    @SerializedName("homeRoomTeacher") val homeRoomTeacher: HomeRoomTeacherDto? = null,
    @SerializedName("students") val students: List<RosterStudentDto>? = null,
)

data class AvailableStudentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("nisn") val nisn: String? = null,
    @SerializedName("nipd") val nipd: String? = null,
)

// ---- Mutation request/result payloads (POST /classes/{classId}/students[/move|/unassign]) ----

data class AssignStudentsRequestDto(
    @SerializedName("studentIds") val studentIds: List<String>,
)

data class AssignStudentsResultDto(
    @SerializedName("class") val schoolClass: ClassDto? = null,
    @SerializedName("students") val students: List<AvailableStudentDto>? = null,
)

data class MoveStudentsRequestDto(
    @SerializedName("targetClassId") val targetClassId: String,
    @SerializedName("studentIds") val studentIds: List<String>,
)

data class MoveStudentsResultDto(
    @SerializedName("moved") val moved: Int? = null,
)

/** [studentStatus] is optional — omitted keeps the student's enrollment status ACTIVE. */
data class UnassignStudentsRequestDto(
    @SerializedName("studentIds") val studentIds: List<String>,
    @SerializedName("studentStatus") val studentStatus: String? = null,
)

data class UnassignStudentsResultDto(
    @SerializedName("class") val schoolClass: ClassDto? = null,
    @SerializedName("students") val students: List<AvailableStudentDto>? = null,
)
