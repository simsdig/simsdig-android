package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceSummary
import com.android.domain.model.attendance.ClockRequest

interface AttendanceRepository {

    suspend fun clockIn(request: ClockRequest): Resource<Attendance>

    suspend fun clockOut(request: ClockRequest): Resource<Attendance>

    suspend fun getAttendanceRecords(): Resource<List<Attendance>>

    suspend fun getTodayAttendance(): Resource<Attendance?>

    suspend fun getAttendanceSummary(): Resource<AttendanceSummary>
}
