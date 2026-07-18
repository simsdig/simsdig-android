package com.android.feature.attendance.domain.repository

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.model.AttendanceSummary
import com.android.feature.attendance.domain.model.AttendanceSettings
import com.android.feature.attendance.domain.model.ClockRequest

interface AttendanceRepository {

    suspend fun clockIn(request: ClockRequest): Resource<Attendance>

    suspend fun clockOut(request: ClockRequest): Resource<Attendance>

    suspend fun getAttendanceRecords(
        page: Int = 1,
        limit: Int = 10,
        month: Int? = null,
        year: Int? = null
    ): Resource<List<Attendance>>

    suspend fun getTodayAttendance(): Resource<Attendance?>

    suspend fun getAttendanceSummary(): Resource<AttendanceSummary>

    suspend fun getAttendanceSettings(userType: String? = null): Resource<AttendanceSettings>
}
