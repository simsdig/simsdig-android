package com.android.domain.usecase.attendance

import com.android.domain.common.Resource
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceSettings
import com.android.domain.model.attendance.ClockRequest
import com.android.domain.model.attendance.LocationData
import com.android.domain.repository.AttendanceRepository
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

