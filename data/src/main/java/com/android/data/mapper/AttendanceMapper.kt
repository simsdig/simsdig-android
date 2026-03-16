package com.android.data.mapper

import com.android.data.source.remote.dto.request.ClockRequestDto
import com.android.data.source.remote.dto.response.AttendanceListResponse
import com.android.data.source.remote.dto.response.AttendanceResponse
import com.android.data.source.remote.dto.response.AttendanceSummaryResponse
import com.android.data.source.remote.dto.response.ResultAttendance
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceMethod
import com.android.domain.model.attendance.AttendanceStatus
import com.android.domain.model.attendance.AttendanceSummary
import com.android.domain.model.attendance.ClockRequest

object AttendanceMapper {

    fun toRequest(clockRequest: ClockRequest): ClockRequestDto {
        return ClockRequestDto(
            method = clockRequest.method,
            lat = clockRequest.lat,
            lng = clockRequest.lng,
            memo = clockRequest.memo?.ifBlank { null },
            photoUrl = clockRequest.photoUrl
        )
    }

    fun toDomain(response: AttendanceResponse): Attendance? {
        val result = response.result ?: return null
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
            permit = result.permit ?: 0,
            sick = result.sick ?: 0,
            absent = result.absent ?: 0,
            businessTrip = result.businessTrip ?: 0,
            total = result.total ?: 0
        )
    }

    private fun mapResultToDomain(result: ResultAttendance): Attendance {
        return Attendance(
            id = result.id,
            userId = result.userId,
            date = result.date,
            status = AttendanceStatus.fromString(result.status),
            checkInAt = result.checkInAt,
            checkOutAt = result.checkOutAt,
            checkInMethod = AttendanceMethod.fromString(result.checkInMethod),
            checkOutMethod = AttendanceMethod.fromString(result.checkOutMethod),
            checkInLat = result.checkInLat,
            checkInLng = result.checkInLng,
            checkOutLat = result.checkOutLat,
            checkOutLng = result.checkOutLng,
            checkInPhotoUrl = result.checkInPhotoUrl,
            checkOutPhotoUrl = result.checkOutPhotoUrl,
            checkInIsOutOfZone = result.checkInIsOutOfZone,
            checkOutIsOutOfZone = result.checkOutIsOutOfZone,
            checkInMemo = result.checkInMemo,
            checkOutMemo = result.checkOutMemo,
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
}
