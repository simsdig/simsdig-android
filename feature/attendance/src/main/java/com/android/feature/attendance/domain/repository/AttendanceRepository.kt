package com.android.feature.attendance.domain.repository

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.PeriodicTapResult
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import java.time.LocalDate
import java.time.YearMonth

interface AttendanceRepository {

    suspend fun getConfig(): Resource<AttendanceConfig>

    suspend fun getSavedConfig(): SavedAttendanceConfig?

    suspend fun checkIn(request: AttendancePunchRequest): Resource<AttendanceRecord>

    suspend fun checkOut(request: AttendancePunchRequest): Resource<AttendanceRecord>

    suspend fun periodicTap(request: PeriodicTapRequest): Resource<PeriodicTapResult>

    suspend fun getHistory(
        page: Int = 1,
        limit: Int = 10,
        from: String? = null,
        to: String? = null
    ): Resource<List<AttendanceRecord>>

    suspend fun getMonthHistory(month: YearMonth): Resource<List<AttendanceRecord>>

    suspend fun getWeek(from: LocalDate, to: LocalDate): Resource<AttendanceWeek>

    suspend fun getSavedWeek(): AttendanceWeek?

    suspend fun getRecap(from: String, to: String): Resource<AttendanceRecap>

    suspend fun submit(request: AttendanceSubmissionRequest): Resource<List<AttendanceRecord>>

    suspend fun cancelSubmission(date: String): Resource<Unit>

    suspend fun getExportRows(month: YearMonth): Resource<AttendancePersonalExport>
}
