package com.android.data.mapper

import com.android.data.source.remote.dto.request.ClockRequestDto
import com.android.data.source.remote.dto.response.AttendanceListResponse
import com.android.data.source.remote.dto.response.AttendanceResponse
import com.android.data.source.remote.dto.response.AttendanceTodayResponse
import com.android.data.source.remote.dto.response.AttendanceSummaryResponse
import com.android.data.source.remote.dto.response.AttendanceSettingsResponse
import com.android.data.source.remote.dto.response.AttendanceSettingsDto
import com.android.data.source.remote.dto.response.DayScheduleDto
import com.android.data.source.remote.dto.response.GeofenceDto
import com.android.data.source.remote.dto.response.GeofencePointDto
import com.android.data.source.remote.dto.response.RoleSettingDto
import com.android.data.source.remote.dto.response.AttendanceRecordDto
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceMethod
import com.android.domain.model.attendance.AttendanceSettings
import com.android.domain.model.attendance.AttendanceStatus
import com.android.domain.model.attendance.AttendanceSummary
import com.android.domain.model.attendance.ClockRequest
import com.android.domain.model.attendance.DaySchedule
import com.android.domain.model.attendance.Geofence
import com.android.domain.model.attendance.GeofencePoint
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
            late = result.late ?: 0,
            permit = result.leave ?: 0,
            sick = result.sick ?: 0,
            absent = result.absent ?: 0,
            businessTrip = result.dispensation ?: 0,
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
