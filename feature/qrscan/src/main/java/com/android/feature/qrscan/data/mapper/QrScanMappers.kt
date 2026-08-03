package com.android.feature.qrscan.data.mapper

import com.android.feature.qrscan.data.remote.dto.QrScanResultDto
import com.android.feature.qrscan.domain.model.CourseAttendanceStatus
import com.android.feature.qrscan.domain.model.QrScanResult
import java.time.LocalDate

/**
 * Server `result.type` values this build can render. This is a **renderer lookup, not a whitelist**:
 * nothing here gates what may be scanned or posted — a type that is missing falls through to
 * [QrScanResult.Unsupported] and the user is told to update, which is what lets Core roll out a new
 * QR feature to people still on an older build.
 */
private const val TYPE_COURSE_ATTENDANCE = "ca"

/**
 * Turns the server's dispatch result into a domain result.
 *
 * Everything nullable is absorbed here. A known type whose payload is missing or unusable is
 * reported as unsupported rather than as a half-built card — the same graceful degradation as an
 * unknown type, because from the screen's point of view they are the same problem.
 */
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

/**
 * The contract says `format: date` (`2026-08-02`), but a date-only column still serialises as a full
 * timestamp on some paths, so take the leading date and ignore whatever follows.
 */
private fun String?.toLocalDateOrNull(): LocalDate? {
    val raw = this?.trim()?.takeIf { it.length >= 10 } ?: return null
    return try {
        LocalDate.parse(raw.substring(0, 10))
    } catch (_: Exception) {
        null
    }
}
