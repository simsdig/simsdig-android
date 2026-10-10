package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Files Izin for one day, or Sakit, Dinas Luar or Cuti over a range, as the caller's own status. */
class SubmitAttendanceStatusUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(request: AttendanceSubmissionRequest): Flow<Resource<List<AttendanceRecord>>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.submit(request))
    }
}
