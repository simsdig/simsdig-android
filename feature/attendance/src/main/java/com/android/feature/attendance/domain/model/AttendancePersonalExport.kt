package com.android.feature.attendance.domain.model

/**
 * The caller's own month from `/me/export/rows`: one row per calendar date, the totals the PDF prints
 * under them, and the school header (KB SG-A-12 rules 64, 70, 71). The server sends only the rows; the
 * file is laid out on the phone, as the web lays it out in the browser.
 */
data class AttendancePersonalExport(
    val school: AttendanceExportSchool,
    /** The period's first and last day, `yyyy-MM-dd`. */
    val from: String,
    val to: String,
    val days: List<AttendanceExportDay>,
    val summary: AttendanceExportSummary
)

data class AttendanceExportSchool(
    val name: String,
    val address: String?,
    /** The school's IANA zone, which the PDF's printed-on date is read in. */
    val timeZone: String
)

/**
 * One row of the Daftar Harian, raw as the server sends it: an empty string is a cell with nothing to
 * report, and the identity columns read `-` where they do not apply (rule 62).
 */
data class AttendanceExportDay(
    val name: String,
    val className: String,
    val nisn: String,
    val jobTitle: String,
    val gtkNumber: String,
    val employmentStatus: String,
    val date: String,
    /** The status label, or empty on a date with no record. */
    val status: String,
    val checkInAt: String,
    val checkOutAt: String,
    /** Null where the cell is empty. */
    val lateMinutes: Int?,
    val earlyLeaveMinutes: Int?,
    val note: String
)

/** The period's totals (rules 61, 91). */
data class AttendanceExportSummary(
    val name: String,
    val present: Int,
    val officialDuty: Int,
    val dispensation: Int,
    val leave: Int,
    val excused: Int,
    val sick: Int,
    val absent: Int,
    /** Days that carried an obligation and have ended. */
    val obligedDays: Int,
    val lateMinutes: Int,
    val earlyLeaveMinutes: Int,
    /** Days Hadir over obliged days, to two decimals. Null when nothing was obliged. */
    val attendancePercent: Double?
)
