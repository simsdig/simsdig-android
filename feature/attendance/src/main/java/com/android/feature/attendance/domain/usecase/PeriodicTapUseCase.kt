package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.PeriodicTapResult
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class PeriodicTapUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(request: PeriodicTapRequest): Flow<Resource<PeriodicTapResult>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.periodicTap(request))
    }
}
