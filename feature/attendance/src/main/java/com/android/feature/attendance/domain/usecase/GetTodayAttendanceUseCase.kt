package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetTodayAttendanceUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(): Flow<Resource<Attendance?>> = flow {
        emit(Resource.Loading())
        val result = attendanceRepository.getTodayAttendance()
        emit(result)
    }
}
