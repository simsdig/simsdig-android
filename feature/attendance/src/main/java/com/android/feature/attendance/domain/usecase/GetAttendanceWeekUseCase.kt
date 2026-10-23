package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.repository.AttendanceRepository
import java.time.LocalDate

class GetAttendanceWeekUseCase(
    private val attendanceRepository: AttendanceRepository
) {

    suspend operator fun invoke(today: LocalDate): Resource<AttendanceWeek> =
        attendanceRepository.getWeek(from = today, to = today.plusDays(HOLIDAY_RANGE_DAYS))

    suspend fun saved(): AttendanceWeek? = attendanceRepository.getSavedWeek()

    companion object {
        const val HOLIDAY_RANGE_DAYS = 365L
    }
}
