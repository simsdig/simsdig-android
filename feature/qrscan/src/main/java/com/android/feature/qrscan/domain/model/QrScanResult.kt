package com.android.feature.qrscan.domain.model

import java.time.LocalDate

/** Unknown server types map to [Unsupported] so an older build keeps working. */
sealed interface QrScanResult {
    val type: String

    data class CourseAttendance(
        override val type: String,
        val attendanceId: String,
        val sessionId: String,
        val courseId: String,
        val courseTitle: String,
        val date: LocalDate?,
        val status: CourseAttendanceStatus,
    ) : QrScanResult

    data class Unsupported(override val type: String) : QrScanResult
}

enum class CourseAttendanceStatus(val label: String) {
    PRESENT("Hadir"),
    SICK("Sakit"),
    PERMIT("Izin"),
    ABSENT("Alpa"),

    DISPENSATION("Dispensasi"),

    UNKNOWN("Tercatat");

    companion object {
        fun from(raw: String?): CourseAttendanceStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}
