package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class ClockOutUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(request: AttendancePunchRequest): Flow<Resource<AttendanceRecord>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.checkOut(request))
    }
}
