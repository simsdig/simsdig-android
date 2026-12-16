package com.android.feature.violation.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ViolationsResponse(
    @field:SerializedName("result") val result: List<ViolationReportDto?>? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: ViolationMetaDto? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class ViolationResponse(
    @field:SerializedName("result") val result: ViolationReportDto? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class ViolationTypesResponse(
    @field:SerializedName("result") val result: List<ViolationTypeDto?>? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: ViolationMetaDto? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class StudentOptionsResponse(
    @field:SerializedName("result") val result: List<StudentOptionDto?>? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class ViolationMetaDto(
    @field:SerializedName("total") val total: Int? = null,
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null
)

data class ViolationReportDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("date") val date: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName("photos") val photos: List<String?>? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("reportedById") val reportedById: String? = null,
    @field:SerializedName("reviewedById") val reviewedById: String? = null,
    @field:SerializedName("reviewedAt") val reviewedAt: String? = null,
    @field:SerializedName("reviewNote") val reviewNote: String? = null,
    @field:SerializedName("violationTypeId") val violationTypeId: String? = null,
    @field:SerializedName("violationType") val violationType: ViolationTypeDto? = null,
    @field:SerializedName("reportedBy") val reportedBy: PersonDto? = null,
    @field:SerializedName("reviewedBy") val reviewedBy: PersonDto? = null,
    @field:SerializedName("students") val students: List<ReportStudentDto?>? = null
)

data class ViolationTypeDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("points") val points: Int? = null,
    @field:SerializedName("isActive") val isActive: Boolean? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("updatedAt") val updatedAt: String? = null
)

data class PersonDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null
)

/** One `ViolationReportStudent` row: [id] is the join row, the student's own id is [student].id. */
data class ReportStudentDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("points") val points: Int? = null,
    @field:SerializedName("student") val student: StudentDto? = null
)

data class StudentDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("nisn") val nisn: String? = null,
    @field:SerializedName("user") val user: StudentUserDto? = null,
    @field:SerializedName("class") val classRoom: ClassDto? = null
)

data class StudentUserDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("image") val image: String? = null
)

data class ClassDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null
)

data class StudentOptionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("nisn") val nisn: String? = null,
    @field:SerializedName("className") val className: String? = null
)
