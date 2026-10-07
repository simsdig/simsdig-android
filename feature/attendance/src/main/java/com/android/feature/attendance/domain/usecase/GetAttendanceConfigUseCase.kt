package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Bootstraps the day-attendance screen and re-fetches the refreshed slot state after every punch. */
class GetAttendanceConfigUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(): Flow<Resource<AttendanceConfig>> = flow {
        emit(Resource.Loading())
        emit(attendanceRepository.getConfig())
    }

    /** The last answer saved for the signed-in account — what the screen opens on offline. */
    suspend fun saved(): SavedAttendanceConfig? = attendanceRepository.getSavedConfig()
}
