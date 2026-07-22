package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.VerifyAttendanceSessionResult
import com.android.feature.attendance.domain.repository.AttendanceSessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class VerifyAttendanceSessionUseCase(
    private val attendanceSessionRepository: AttendanceSessionRepository
) {
    operator fun invoke(sessionId: String, payload: String): Flow<Resource<VerifyAttendanceSessionResult>> = flow {
        emit(Resource.Loading())
        emit(attendanceSessionRepository.verifySession(sessionId, payload))
    }
}
