package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.ClockRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceResponse
import com.android.feature.attendance.data.remote.dto.AttendanceTodayResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSummaryResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSettingsResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSettingsDto
import com.android.feature.attendance.data.remote.dto.RoleSettingDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.model.AttendanceMethod
import com.android.feature.attendance.domain.model.AttendanceSettings
import com.android.feature.attendance.domain.model.AttendanceStatus
import com.android.feature.attendance.domain.model.AttendanceSummary
import com.android.feature.attendance.domain.model.ClockRequest
import com.android.feature.attendance.domain.model.DaySchedule
import com.android.feature.attendance.domain.model.Geofence
import com.android.feature.attendance.domain.model.GeofencePoint
import java.util.Locale

object AttendanceMapper {

    fun toRequest(clockRequest: ClockRequest): ClockRequestDto {
        return ClockRequestDto(
            method = clockRequest.method,
            latitude = clockRequest.lat,
            longitude = clockRequest.lng,
            memo = clockRequest.memo?.ifBlank { null },
            image = clockRequest.photoUrl,
            status = clockRequest.status?.toApiValue()
        )
    }

    fun toDomain(response: AttendanceResponse): Attendance? {
        val result = response.result ?: return null
        return mapResultToDomain(result)
    }

    fun toDomain(response: AttendanceTodayResponse): Attendance? {
        val result = response.result?.record ?: return null
        return mapResultToDomain(result)
    }

    fun toDomainList(response: AttendanceListResponse): List<Attendance> {
        return response.result?.mapNotNull { mapResultToDomain(it) } ?: emptyList()
    }

    fun toSummaryDomain(response: AttendanceSummaryResponse): AttendanceSummary? {
        val result = response.result ?: return null
        return AttendanceSummary(
            present = result.present ?: 0,
            late = 0,
            permit = result.permit ?: 0,
            sick = result.sick ?: 0,
            absent = result.alpha ?: 0,
            businessTrip = result.onDuty ?: 0,
            total = result.total ?: 0
        )
    }

    fun toSettingsDomain(response: AttendanceSettingsResponse, userType: String?): AttendanceSettings? {
        val result = response.result ?: return null

        val roleSettings = selectRoleSettings(result, userType) ?: RoleSettingDto(
            timezone = result.timezone,
            geofence = result.geofence,
            lateToleranceMinutes = result.lateToleranceMinutes,
            absentToleranceMinutes = result.absentToleranceMinutes,
            checkOutEnd = result.checkOutEnd,
            schedule = result.schedule
        )

        val timezone = roleSettings.timezone ?: "Asia/Jakarta"
        val geofence = roleSettings.geofence?.let {
            Geofence(
                type = it.type ?: "circle",
                lat = it.lat ?: 0.0,
                lng = it.lng ?: 0.0,
                radius = it.radius ?: 100.0,
                points = it.points?.mapNotNull { pointDto ->
                    if (pointDto.lat != null && pointDto.lng != null) {
                        GeofencePoint(lat = pointDto.lat, lng = pointDto.lng)
                    } else null
                } ?: emptyList()
            )
        } ?: Geofence(type = "circle", lat = 0.0, lng = 0.0, radius = 100.0)

        val schedule = roleSettings.schedule?.mapNotNull { dto ->
            if (dto.day != null) {
                DaySchedule(
                    day = dto.day,
                    isActive = dto.isActive ?: false,
                    schoolStart = dto.schoolStart,
                    schoolEnd = dto.schoolEnd,
                    checkInStart = dto.checkInStart,
                    checkInEnd = dto.checkInEnd,
                    checkOutStart = dto.checkOutStart,
                    checkOutEnd = dto.checkOutEnd,
                    checkOutTime = dto.checkOutTime
                )
            } else null
        } ?: emptyList()

        return AttendanceSettings(
            schoolName = result.timezone?.substringBefore("/") ?: "School",
            timezone = timezone,
            geofence = geofence,
            lateToleranceMinutes = roleSettings.lateToleranceMinutes ?: 10,
            absentToleranceMinutes = roleSettings.absentToleranceMinutes ?: 60,
            checkOutEnd = roleSettings.checkOutEnd ?: "17:00",
            schedule = schedule
        )
    }

    private fun selectRoleSettings(result: AttendanceSettingsDto, userType: String?): RoleSettingDto? {
        return when (userType?.lowercase(Locale.ROOT)) {
            "teacher", "guru" -> result.teacher ?: result.student ?: result.staff
            "staff", "tendik" -> result.staff ?: result.student ?: result.teacher
            "student", "siswa" -> result.student ?: result.teacher ?: result.staff
            else -> result.student ?: result.teacher ?: result.staff
        }
    }

    private fun mapResultToDomain(result: AttendanceRecordDto): Attendance {
        return Attendance(
            id = result.id,
            userId = result.userId,
            date = result.date,
            status = AttendanceStatus.fromString(result.status),
            checkInAt = result.checkInAt,
            checkOutAt = result.checkOutAt,
            checkInMethod = AttendanceMethod.fromString(result.checkInMethod),
            checkOutMethod = AttendanceMethod.fromString(result.checkOutMethod),
            checkInLat = result.checkInGps?.latitude,
            checkInLng = result.checkInGps?.longitude,
            checkOutLat = result.checkOutGps?.latitude,
            checkOutLng = result.checkOutGps?.longitude,
            checkInPhotoUrl = result.image, // ApiDog response uses "image"
            checkOutPhotoUrl = result.image, // Note: response usually returns the same image field for current record
            checkInIsOutOfZone = result.isOutOfZone,
            checkOutIsOutOfZone = result.isOutOfZone,
            checkInMemo = result.memo,
            checkOutMemo = result.memo,
            lateMinutes = result.lateDuration,
            earlyLeaveMinutes = result.earlyDepartureDuration,
            notes = result.notes,
            evidenceUrl = result.evidenceUrl,
            letterId = result.letterId,
            markedById = result.markedById,
            createdAt = result.createdAt,
            updatedAt = result.updatedAt,
            userName = result.user?.name,
            userImage = result.user?.image,
            userType = result.user?.userType
        )
    }

    private fun AttendanceStatus.toApiValue(): String {
        return when (this) {
            AttendanceStatus.PERMISSION -> "PERMIT"
            else -> name
        }
    }
}
