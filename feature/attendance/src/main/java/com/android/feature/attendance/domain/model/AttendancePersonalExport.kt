package com.android.feature.attendance.domain.model

data class AttendancePersonalExport(
    val school: AttendanceExportSchool,
    val from: String,
    val to: String,
    val days: List<AttendanceExportDay>,
    val summary: AttendanceExportSummary
)

data class AttendanceExportSchool(
    val name: String,
    val address: String?,
    val timeZone: String
)

data class AttendanceExportDay(
    val name: String,
    val className: String,
    val nisn: String,
    val jobTitle: String,
    val gtkNumber: String,
    val employmentStatus: String,
    val date: String,
    val status: String,
    val checkInAt: String,
    val checkOutAt: String,
    val lateMinutes: Int?,
    val earlyLeaveMinutes: Int?,
    val note: String
)

data class AttendanceExportSummary(
    val name: String,
    val present: Int,
    val officialDuty: Int,
    val dispensation: Int,
    val leave: Int,
    val excused: Int,
    val sick: Int,
    val absent: Int,
    val obligedDays: Int,
    val lateMinutes: Int,
    val earlyLeaveMinutes: Int,
    val attendancePercent: Double?
)
