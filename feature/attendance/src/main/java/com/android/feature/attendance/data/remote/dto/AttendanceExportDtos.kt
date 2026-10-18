package com.android.feature.attendance.data.remote.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

// `GET /api/attendance/me/export/rows`: the caller's own month as rows, which the phone lays out as a
// file (SG-157 on the web, SG-187 on iOS). The shapes are the web repo's
// `openapi/components/schemas/attendance-export-*.json`; `userId` and the summary's identity columns
// are never printed by the personal file, so they are left out.

data class AttendanceExportRowsResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: AttendancePersonalExportDto? = null
)

data class AttendancePersonalExportDto(
    @field:SerializedName("school") val school: AttendanceExportSchoolDto? = null,
    @field:SerializedName("from") val from: String? = null,
    @field:SerializedName("to") val to: String? = null,
    @field:SerializedName("days") val days: List<AttendanceExportDayDto>? = null,
    @field:SerializedName("summary") val summary: AttendanceExportSummaryDto? = null
)

data class AttendanceExportSchoolDto(
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("address") val address: String? = null,
    @field:SerializedName("timeZone") val timeZone: String? = null
)

/**
 * One date of the Daftar Harian. Every cell is raw: the date ISO, the times `HH:mm` in the school's
 * zone, and an empty string where there is nothing to report. The minutes are a number or `""`, so
 * they arrive as JSON and are read by the mapper.
 */
data class AttendanceExportDayDto(
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("className") val className: String? = null,
    @field:SerializedName("nisn") val nisn: String? = null,
    @field:SerializedName("jobTitle") val jobTitle: String? = null,
    @field:SerializedName("gtkNumber") val gtkNumber: String? = null,
    @field:SerializedName("employmentStatus") val employmentStatus: String? = null,
    @field:SerializedName("date") val date: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("checkInAt") val checkInAt: String? = null,
    @field:SerializedName("checkOutAt") val checkOutAt: String? = null,
    @field:SerializedName("lateMinutes") val lateMinutes: JsonElement? = null,
    @field:SerializedName("earlyLeaveMinutes") val earlyLeaveMinutes: JsonElement? = null,
    @field:SerializedName("note") val note: String? = null
)

// The count keys are the status enum's own spelling, UPPERCASE on the wire, as in the recap.
data class AttendanceExportSummaryDto(
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("counts") val counts: AttendanceExportCountsDto? = null,
    @field:SerializedName("obligedDays") val obligedDays: Int? = null,
    @field:SerializedName("lateMinutes") val lateMinutes: Int? = null,
    @field:SerializedName("earlyLeaveMinutes") val earlyLeaveMinutes: Int? = null,
    @field:SerializedName("attendancePercent") val attendancePercent: Double? = null
)

data class AttendanceExportCountsDto(
    @field:SerializedName("PRESENT") val present: Int? = null,
    @field:SerializedName("OFFICIAL_DUTY") val officialDuty: Int? = null,
    @field:SerializedName("DISPENSATION") val dispensation: Int? = null,
    @field:SerializedName("LEAVE") val leave: Int? = null,
    @field:SerializedName("EXCUSED") val excused: Int? = null,
    @field:SerializedName("SICK") val sick: Int? = null,
    @field:SerializedName("ABSENT") val absent: Int? = null
)
