package com.android.feature.attendance.domain.repository

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord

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

    suspend fun getRecap(from: String, to: String): Resource<AttendanceRecap>
}
