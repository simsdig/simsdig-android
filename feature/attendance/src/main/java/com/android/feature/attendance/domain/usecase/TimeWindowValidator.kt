package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceSettings
import com.android.feature.attendance.domain.model.DaySchedule
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Validates attendance time windows based on school schedule.
 * Determines if current time is within clock-in or clock-out windows.
 *
 * Pure domain logic, no Android dependencies.
 */
object TimeWindowValidator {
    private const val DEFAULT_TIMEZONE = "Asia/Jakarta"

    data class TimeWindow(
        val startTime: LocalTime,
        val endTime: LocalTime
    )

    data class WindowValidationResult(
        val isWithinCheckInWindow: Boolean,
        val isWithinCheckOutWindow: Boolean,
        val hasEnteredCheckOutPeriod: Boolean,
        val currentTime: LocalTime,
        val checkInWindow: TimeWindow?,
        val checkOutWindow: TimeWindow?
    )

    /**
     * Get current time in school's timezone
     */
    fun getCurrentTime(timezone: String): LocalTime {
        val zoneId = safeZoneId(timezone)
        val now = ZonedDateTime.now(zoneId)
        return now.toLocalTime()
    }

    /**
     * Validate if current time is within attendance windows
     */
    fun validateTimeWindows(settings: AttendanceSettings): WindowValidationResult {
        val currentTime = getCurrentTime(settings.timezone)
        val today = getCurrentDayOfWeek(settings.timezone)

        val todaySchedule = findTodaySchedule(settings.schedule, today)

        val checkInWindow = if (todaySchedule?.isActive == true && todaySchedule.checkInStart != null) {
            val checkInStartTime = parseTime(todaySchedule.checkInStart)
            if (checkInStartTime == null) {
                null
            } else {
            val checkInDeadline = parseTime(todaySchedule.checkInEnd)
                ?: parseTime(todaySchedule.checkOutTime)
                ?: run {
                val effectiveToleranceMinutes = settings.absentToleranceMinutes.coerceIn(0, 1439)
                val toleranceEndTime = checkInStartTime.plusMinutes(effectiveToleranceMinutes.toLong())
                if (toleranceEndTime.isBefore(checkInStartTime)) {
                    LocalTime.of(23, 59)
                } else {
                    toleranceEndTime
                }
            }
            val checkInEndTime = extendDeadlineWithTolerance(checkInDeadline, settings.lateToleranceMinutes)
            TimeWindow(
                startTime = checkInStartTime,
                endTime = checkInEndTime
            )
            }
        } else {
            null
        }

        val checkOutWindow = if (todaySchedule?.isActive == true) {
            val checkOutTime = parseTime(todaySchedule.checkOutStart ?: todaySchedule.checkOutTime)
            val checkOutDeadline = parseTime(todaySchedule.checkOutEnd)
                ?: parseTime(settings.checkOutEnd)
                ?: LocalTime.of(17, 0)
            val checkOutEndTime = extendDeadlineWithTolerance(checkOutDeadline, settings.lateToleranceMinutes)
            if (checkOutTime != null) {
                TimeWindow(
                    startTime = checkOutTime,
                    endTime = checkOutEndTime
                )
            } else {
                null
            }
        } else {
            null
        }

        val isWithinCheckInWindow = checkInWindow?.let {
            !currentTime.isBefore(it.startTime) && !currentTime.isAfter(it.endTime)
        } ?: false

        val isWithinCheckOutWindow = checkOutWindow?.let {
            !currentTime.isBefore(it.startTime) && !currentTime.isAfter(it.endTime)
        } ?: false
        val hasEnteredCheckOutPeriod = checkOutWindow?.let {
            !currentTime.isBefore(it.startTime)
        } ?: false

        return WindowValidationResult(
            isWithinCheckInWindow = isWithinCheckInWindow,
            isWithinCheckOutWindow = isWithinCheckOutWindow,
            hasEnteredCheckOutPeriod = hasEnteredCheckOutPeriod,
            currentTime = currentTime,
            checkInWindow = checkInWindow,
            checkOutWindow = checkOutWindow
        )
    }

    /**
     * Check if specific time is within a window
     */
    fun isTimeWithinWindow(time: LocalTime, window: TimeWindow): Boolean {
        return !time.isBefore(window.startTime) && !time.isAfter(window.endTime)
    }

    /**
     * Get current day of week (1 = Monday, 7 = Sunday)
     */
    private fun getCurrentDayOfWeek(timezone: String): Int {
        val zoneId = safeZoneId(timezone)
        val dayOfWeek = ZonedDateTime.now(zoneId).dayOfWeek.value
        return dayOfWeek
    }

    private fun safeZoneId(timezone: String): ZoneId {
        return runCatching { ZoneId.of(timezone) }
            .getOrElse { ZoneId.of(DEFAULT_TIMEZONE) }
    }

    private fun parseTime(value: String?): LocalTime? {
        if (value.isNullOrBlank()) return null
        val time = value.trim()
        return runCatching { LocalTime.parse(time, DateTimeFormatter.ofPattern("HH:mm")) }
            .getOrElse {
                runCatching { LocalTime.parse(time, DateTimeFormatter.ofPattern("HH:mm:ss")) }
                    .getOrNull()
            }
    }

    private fun extendDeadlineWithTolerance(deadline: LocalTime, toleranceMinutes: Int): LocalTime {
        val safeTolerance = toleranceMinutes.coerceIn(0, 1439)
        val extended = deadline.plusMinutes(safeTolerance.toLong())
        return if (extended.isBefore(deadline)) LocalTime.of(23, 59) else extended
    }

    private fun findTodaySchedule(schedule: List<DaySchedule>, isoDayOfWeek: Int): DaySchedule? {
        val exact = schedule.find { it.day == isoDayOfWeek }
        if (exact != null) return exact

        val fallbackDays = listOf(
            isoDayOfWeek - 1,            // 0-6 Monday-Sunday
            (isoDayOfWeek % 7) + 1,      // 1-7 Sunday-Saturday
            isoDayOfWeek % 7             // 0-6 Sunday-Saturday
        )

        return fallbackDays
            .filter { it >= 0 }
            .firstNotNullOfOrNull { candidate -> schedule.find { it.day == candidate } }
    }
}
