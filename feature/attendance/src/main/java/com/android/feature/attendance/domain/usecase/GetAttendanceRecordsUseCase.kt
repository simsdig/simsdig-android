package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.YearMonth

class GetAttendanceRecordsUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(
        page: Int = 1,
        limit: Int = 10,
        from: String? = null,
        to: String? = null
    ): Flow<Resource<List<AttendanceRecord>>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.getHistory(page, limit, from, to))
    }

    /** One whole month of the own history, from the saved copy when the read fails offline. */
    fun forMonth(month: YearMonth): Flow<Resource<List<AttendanceRecord>>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.getMonthHistory(month))
    }
}
