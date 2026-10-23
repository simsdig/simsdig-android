package com.android.feature.qrscan.data.mapper

import com.android.feature.qrscan.data.remote.dto.QrScanResultDto
import com.android.feature.qrscan.domain.model.CourseAttendanceStatus
import com.android.feature.qrscan.domain.model.QrScanResult
import java.time.LocalDate

private const val TYPE_COURSE_ATTENDANCE = "ca"

fun QrScanResultDto?.toDomain(): QrScanResult {
    val type = this?.type?.trim().orEmpty()

    return when (type) {
        TYPE_COURSE_ATTENDANCE -> this?.courseAttendance?.let { dto ->
            QrScanResult.CourseAttendance(
                type = type,
                attendanceId = dto.attendanceId.orEmpty(),
                sessionId = dto.sessionId.orEmpty(),
                courseId = dto.courseId.orEmpty(),
                courseTitle = dto.courseTitle?.takeIf { it.isNotBlank() } ?: "Kelas",
                date = dto.date.toLocalDateOrNull(),
                status = CourseAttendanceStatus.from(dto.status),
            )
        } ?: QrScanResult.Unsupported(type)

        else -> QrScanResult.Unsupported(type)
    }
}

private fun String?.toLocalDateOrNull(): LocalDate? {
    val raw = this?.trim()?.takeIf { it.length >= 10 } ?: return null
    return try {
        LocalDate.parse(raw.substring(0, 10))
    } catch (_: Exception) {
        null
    }
}
