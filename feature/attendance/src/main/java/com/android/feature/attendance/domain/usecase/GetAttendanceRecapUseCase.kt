package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetAttendanceRecapUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(from: String, to: String): Flow<Resource<AttendanceRecap>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.getRecap(from, to))
    }
}
