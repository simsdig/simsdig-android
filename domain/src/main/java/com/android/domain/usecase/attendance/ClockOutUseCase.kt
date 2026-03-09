package com.android.domain.usecase.attendance

import com.android.domain.common.Resource
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.ClockRequest
import com.android.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class ClockOutUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(request: ClockRequest): Flow<Resource<Attendance>> = flow {
        emit(Resource.Loading())
        val result = attendanceRepository.clockOut(request)
        emit(result)
    }
}
