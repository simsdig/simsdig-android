package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceSummary
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetAttendanceSummaryUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(): Flow<Resource<AttendanceSummary>> = flow {
        emit(Resource.Loading())
        val result = attendanceRepository.getAttendanceSummary()
        emit(result)
    }
}
