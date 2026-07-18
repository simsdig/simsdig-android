package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.model.AttendanceSettings
import com.android.feature.attendance.domain.model.ClockRequest
import com.android.feature.attendance.domain.model.LocationData
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class ClockOutUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(
        request: ClockRequest,
        userLocation: LocationData,
        settings: AttendanceSettings
    ): Flow<Resource<Attendance>> = flow {
        emit(Resource.Loading())

        // Validate time window
        val timeValidation = TimeWindowValidator.validateTimeWindows(settings)
        if (!timeValidation.isWithinCheckOutWindow) {
            emit(Resource.Error("Clock-out window: ${timeValidation.checkOutWindow?.startTime} - ${timeValidation.checkOutWindow?.endTime}"))
            return@flow
        }

        // Update request with current location
        val updatedRequest = request.copy(
            lat = userLocation.latitude,
            lng = userLocation.longitude
        )

        // Call repository
        val result = attendanceRepository.clockOut(updatedRequest)
        emit(result)
    }
}
