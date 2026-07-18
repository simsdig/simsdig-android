package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.model.AttendanceSettings
import com.android.feature.attendance.domain.model.ClockRequest
import com.android.feature.attendance.domain.model.LocationData
import com.android.feature.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class ClockInUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(
        request: ClockRequest,
        userLocation: LocationData,
        settings: AttendanceSettings,
        userRole: String
    ): Flow<Resource<Attendance>> = flow {
        emit(Resource.Loading())

        // Validate time window
        val timeValidation = TimeWindowValidator.validateTimeWindows(settings)
        if (!timeValidation.isWithinCheckInWindow) {
            emit(Resource.Error("Clock-in window: ${timeValidation.checkInWindow?.startTime} - ${timeValidation.checkInWindow?.endTime}"))
            return@flow
        }

        // Check zone status
        val schoolZone = ZoneDetector.SchoolZone(
            centerLat = settings.geofence.lat,
            centerLng = settings.geofence.lng,
            radiusMeters = settings.geofence.radius,
            type = settings.geofence.type,
            polygonPoints = settings.geofence.points
        )
        val isInsideZone = ZoneDetector.isUserInsideZone(userLocation, schoolZone)

        // Validate status selection for outside zone
        if (!isInsideZone && request.status == null) {
            emit(Resource.Error("Status diperlukan untuk clock-in di luar zona"))
            return@flow
        }

        // Update request with current location and status logic
        val updatedRequest = request.copy(
            lat = userLocation.latitude,
            lng = userLocation.longitude
        )

        // Call repository
        val result = attendanceRepository.clockIn(updatedRequest)
        emit(result)
    }
}
