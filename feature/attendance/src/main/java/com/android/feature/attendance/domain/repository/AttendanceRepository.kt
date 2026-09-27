package com.android.feature.attendance.domain.repository

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.PeriodicTapResult

interface AttendanceRepository {

    suspend fun getConfig(): Resource<AttendanceConfig>

    suspend fun checkIn(request: AttendancePunchRequest): Resource<AttendanceRecord>

    suspend fun checkOut(request: AttendancePunchRequest): Resource<AttendanceRecord>

    suspend fun periodicTap(request: PeriodicTapRequest): Resource<PeriodicTapResult>

    suspend fun getHistory(
        page: Int = 1,
        limit: Int = 10,
        from: String? = null,
        to: String? = null
    ): Resource<List<AttendanceRecord>>

    suspend fun getRecap(from: String, to: String): Resource<AttendanceRecap>

    /** Fills Izin, Sakit, Dinas Luar or Cuti for the caller. Answers the day records written. */
    suspend fun submit(request: AttendanceSubmissionRequest): Resource<List<AttendanceRecord>>

    /** Withdraws the caller's own submission on [date] (`yyyy-MM-dd`), while it has not passed. */
    suspend fun cancelSubmission(date: String): Resource<Unit>
}
