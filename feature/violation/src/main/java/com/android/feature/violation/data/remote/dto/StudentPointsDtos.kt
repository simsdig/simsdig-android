package com.android.feature.violation.data.remote.dto

import com.google.gson.annotations.SerializedName

data class StudentPointsResponse(
    @field:SerializedName("result") val result: List<StudentPointsDto?>? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: ViolationMetaDto? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class StudentPointsDetailResponse(
    @field:SerializedName("result") val result: StudentPointsDetailDto? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class AchievementOptionsResponse(
    @field:SerializedName("result") val result: List<AchievementOptionDto?>? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class PointReductionResponse(
    @field:SerializedName("result") val result: PointReductionDto? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class ClassOptionsResponse(
    @field:SerializedName("result") val result: List<ClassOptionDto?>? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: ViolationMetaDto? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class StudentPointsDto(
    @field:SerializedName("studentId") val studentId: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("nisn") val nisn: String? = null,
    @field:SerializedName("image") val image: String? = null,
    @field:SerializedName("className") val className: String? = null,
    @field:SerializedName("points") val points: Int? = null,
    @field:SerializedName("atLimit") val atLimit: Boolean? = null,
    @field:SerializedName("limit") val limit: Int? = null
)

data class StudentPointsDetailDto(
    @field:SerializedName("studentId") val studentId: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("nisn") val nisn: String? = null,
    @field:SerializedName("image") val image: String? = null,
    @field:SerializedName("className") val className: String? = null,
    @field:SerializedName("points") val points: Int? = null,
    @field:SerializedName("atLimit") val atLimit: Boolean? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("history") val history: List<ViolationReportDto?>? = null,
    @field:SerializedName("reductions") val reductions: List<PointReductionDto?>? = null
)

data class PointReductionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("points") val points: Int? = null,
    @field:SerializedName("reason") val reason: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("recordedBy") val recordedBy: PersonDto? = null,
    @field:SerializedName("achievement") val achievement: AchievementRefDto? = null
)

data class ClassOptionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("academicStartYear") val academicStartYear: Int? = null
)

data class AchievementRefDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null
)

data class AchievementOptionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("level") val level: String? = null,
    @field:SerializedName("rank") val rank: Int? = null,
    @field:SerializedName("date") val date: String? = null
)

data class CreatePointReductionRequest(
    @field:SerializedName("points") val points: Int,
    @field:SerializedName("reason") val reason: String,
    @field:SerializedName("achievementId") val achievementId: String?,
    @field:SerializedName("idempotencyKey") val idempotencyKey: String
)

data class OwnViolationPointsResponse(
    @field:SerializedName("result") val result: OwnViolationPointsDto? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null
)

data class OwnViolationPointsDto(
    @field:SerializedName("totalPoints") val totalPoints: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null
)
