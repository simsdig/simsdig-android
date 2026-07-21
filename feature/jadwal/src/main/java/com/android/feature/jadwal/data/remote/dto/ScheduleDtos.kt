package com.android.feature.jadwal.data.remote.dto

import com.google.gson.annotations.SerializedName

// ---------- Envelope ----------

/** Standard SIMSDIG envelope: { success, message, meta, result }. */
data class ScheduleListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: ScheduleMetaDto? = null,
    @field:SerializedName("result") val result: List<ScheduleDto>? = null,
)

data class ScheduleMetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("total") val total: Int? = null,
)

// ---------- Entry ----------

/**
 * One timetable entry. Every field is nullable — the mapper is the single place that
 * validates and drops bad rows.
 */
data class ScheduleDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("dayOfWeek") val dayOfWeek: Int? = null,
    @field:SerializedName("classSubject") val classSubject: ClassSubjectDto? = null,
    @field:SerializedName("timeSlot") val timeSlot: TimeSlotDto? = null,
    @field:SerializedName("academicPeriod") val academicPeriod: AcademicPeriodDto? = null,
)

data class ClassSubjectDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("class") val clazz: ClassDto? = null,
    @field:SerializedName("subject") val subject: SubjectDto? = null,
    @field:SerializedName("teacher") val teacher: TeacherDto? = null,
)

data class ClassDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("grade") val grade: Int? = null,
)

data class SubjectDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("code") val code: String? = null,
)

data class TeacherDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)

data class TimeSlotDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("startTime") val startTime: String? = null,
    @field:SerializedName("endTime") val endTime: String? = null,
    @field:SerializedName("order") val order: Int? = null,
)

data class AcademicPeriodDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)
