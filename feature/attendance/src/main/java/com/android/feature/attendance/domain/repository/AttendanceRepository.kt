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

    /**
     * Today's config from the server. An answer that decodes is also saved for the signed-in
     * account, replacing the last one; a failure on the way there and back is tagged `isOffline`.
     */
    suspend fun getConfig(): Resource<AttendanceConfig>

    /**
     * The last config [getConfig] saved for the signed-in account, whatever its date, or null when
     * there is none. Whether it may still be drawn is [SavedAttendanceConfig.isForDateOf]'s call.
     */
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

    /**
     * The caller's own days in [month], read whole. Every answer is saved for the signed-in account;
     * when the read fails on the way there and back, a month saved before is answered from that copy
     * instead, and a month never read fails as usual.
     */
    suspend fun getMonthHistory(month: YearMonth): Resource<List<AttendanceRecord>>

    /**
     * The weekly schedule and the holidays from [from] to [to], both included (at most 366 days).
     * Every answer is saved for the signed-in account, replacing the last one; when the read fails on
     * the way there and back, the saved copy is answered instead, and with none it fails as usual.
     */
    suspend fun getWeek(from: LocalDate, to: LocalDate): Resource<AttendanceWeek>

    /** The last week [getWeek] saved for the signed-in account, or null when there is none. */
    suspend fun getSavedWeek(): AttendanceWeek?

    suspend fun getRecap(from: String, to: String): Resource<AttendanceRecap>

    /** Fills Izin, Sakit, Dinas Luar or Cuti for the caller. Answers the day records written. */
    suspend fun submit(request: AttendanceSubmissionRequest): Resource<List<AttendanceRecord>>

    /** Withdraws the caller's own submission on [date] (`yyyy-MM-dd`), while it has not passed. */
    suspend fun cancelSubmission(date: String): Resource<Unit>

    /** The caller's own [month] as the rows its download is laid out from. Needs the network. */
    suspend fun getExportRows(month: YearMonth): Resource<AttendancePersonalExport>
}
