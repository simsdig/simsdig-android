package com.android.domain.usecase.attendance

import com.android.domain.model.attendance.Attendance
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Calculates late tolerance and determines if clock-in is late.
 * Pure domain logic for attendance late handling.
 */
object LateTolerance {

    data class LateInfo(
        val isLate: Boolean,
        val lateMinutes: Int,
        val lateMessage: String,
        val isWithinTolerance: Boolean,
        val exceedsTolerance: Boolean
    )

    fun calculateLateInfo(
        actualTime: String,
        deadlineTime: String,
        lateToleranceMinutes: Int
    ): LateInfo {
        val formatter = DateTimeFormatter.ofPattern("HH:mm")
        val actual = LocalTime.parse(actualTime, formatter)
        val deadline = LocalTime.parse(deadlineTime, formatter)

        val isLate = actual.isAfter(deadline)
        val lateMinutes = if (isLate) {
            java.time.temporal.ChronoUnit.MINUTES.between(deadline, actual).toInt()
        } else {
            0
        }
        val isWithinTolerance = !isLate || lateMinutes <= lateToleranceMinutes
        val exceedsTolerance = isLate && lateMinutes > lateToleranceMinutes

        val lateMessage = when {
            !isLate -> "Tepat waktu"
            lateMinutes == 1 && isWithinTolerance -> "Anda terlambat 1 menit namun masih dalam toleransi $lateToleranceMinutes menit"
            lateMinutes == 1 && exceedsTolerance -> "Anda terlambat 1 menit (melewati toleransi $lateToleranceMinutes menit)"
            isWithinTolerance -> "Anda terlambat $lateMinutes menit namun masih dalam toleransi $lateToleranceMinutes menit"
            else -> "Anda terlambat $lateMinutes menit (melewati toleransi $lateToleranceMinutes menit)"
        }

        return LateInfo(
            isLate = isLate,
            lateMinutes = lateMinutes,
            lateMessage = lateMessage,
            isWithinTolerance = isWithinTolerance,
            exceedsTolerance = exceedsTolerance
        )
    }

    /**
     * Format late minutes to Indonesian text
     * Examples: 1 menit, 5 menit, 1 jam, 1 jam 30 menit
     */
    fun formatLateMinutes(minutes: Int): String {
        return when {
            minutes == 0 -> "0 menit"
            minutes < 60 -> "$minutes menit"
            minutes % 60 == 0 -> "${minutes / 60} jam"
            else -> {
                val hours = minutes / 60
                val mins = minutes % 60
                "$hours jam $mins menit"
            }
        }
    }

    /**
     * Generate late message in Indonesian
     */
    fun generateLateMessage(lateMinutes: Int): String {
        return if (lateMinutes > 0) {
            "Anda terlambat ${formatLateMinutes(lateMinutes)}"
        } else {
            "Tepat waktu"
        }
    }
}
