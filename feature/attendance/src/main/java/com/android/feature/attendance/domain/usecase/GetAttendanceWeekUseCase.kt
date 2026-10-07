package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.repository.AttendanceRepository
import java.time.LocalDate

/**
 * The weekly schedule and the holidays (SG-200, KB SG-A-12 rules 99 and 100): read on every online
 * open and saved per account, answered from the saved copy when the read cannot reach the server.
 */
class GetAttendanceWeekUseCase(
    private val attendanceRepository: AttendanceRepository
) {

    /**
     * The week, and the holidays from [today] to [HOLIDAY_RANGE_DAYS] days after it — the longest
     * range the route accepts (366 days, both ends included), so a whole school year of holidays is
     * known offline after one read.
     */
    suspend operator fun invoke(today: LocalDate): Resource<AttendanceWeek> =
        attendanceRepository.getWeek(from = today, to = today.plusDays(HOLIDAY_RANGE_DAYS))

    /** The last week saved for the signed-in account — what an offline day is drawn from. */
    suspend fun saved(): AttendanceWeek? = attendanceRepository.getSavedWeek()

    companion object {
        /** `to` is at most 365 days after `from`: 366 days with both ends included (E-170093). */
        const val HOLIDAY_RANGE_DAYS = 365L
    }
}
