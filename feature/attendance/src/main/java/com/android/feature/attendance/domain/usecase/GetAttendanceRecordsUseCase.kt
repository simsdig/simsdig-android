package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetAttendanceRecordsUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(
        page: Int = 1,
        limit: Int = 10,
        month: Int? = null,
        year: Int? = null
    ): Flow<Resource<List<Attendance>>> = flow {
        emit(Resource.Loading())
        val result = attendanceRepository.getAttendanceRecords(page, limit, month, year)
        emit(result)
    }
}
