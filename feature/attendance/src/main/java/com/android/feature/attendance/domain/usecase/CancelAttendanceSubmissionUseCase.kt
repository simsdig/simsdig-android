package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Withdraws the caller's own submission on one date that has not passed yet. */
class CancelAttendanceSubmissionUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(date: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.cancelSubmission(date))
    }
}
