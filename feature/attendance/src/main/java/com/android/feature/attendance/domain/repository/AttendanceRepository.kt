package com.android.feature.attendance.domain.repository

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSummary

interface AttendanceRepository {

    suspend fun getConfig(): Resource<AttendanceConfig>

    suspend fun checkIn(request: AttendancePunchRequest): Resource<AttendanceRecord>

    suspend fun checkOut(request: AttendancePunchRequest): Resource<AttendanceRecord>

    suspend fun getHistory(
        page: Int = 1,
        limit: Int = 10,
        from: String? = null,
        to: String? = null
    ): Resource<List<AttendanceRecord>>

    suspend fun getSummary(period: String = "30d"): Resource<AttendanceSummary>
}
