package com.android.feature.attendance.data.remote

import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceExportRowsResponse
import com.android.feature.attendance.data.remote.dto.AttendancePunchRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSubmissionRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse
import com.android.feature.attendance.data.remote.dto.PeriodicTapRequestDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface AttendanceApiService {

    @GET("api/attendance/me/config")
    suspend fun getConfig(): Response<AttendanceConfigResponse>

    /**
     * The weekly schedule and the holidays of `from`..`to` (`yyyy-MM-dd`, both included). The range
     * covers at most 366 days; a longer one is refused with E-170093.
     */
    @GET("api/attendance/me/schedule")
    suspend fun getWeek(
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<AttendanceWeekResponse>

    @POST("api/attendance/me/check-in")
    suspend fun checkIn(@Body request: AttendancePunchRequestDto): Response<AttendanceRecordResponse>

    @POST("api/attendance/me/check-out")
    suspend fun checkOut(@Body request: AttendancePunchRequestDto): Response<AttendanceRecordResponse>

    @POST("api/attendance/me/periodic-tap")
    suspend fun periodicTap(@Body request: PeriodicTapRequestDto): Response<PeriodicTapResponse>

    /** `limit` is capped at 100 by the route's own schema — a larger value is refused with a 400. */
    @GET("api/attendance/me/history")
    suspend fun getHistory(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 10,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<AttendanceRecordListResponse>

    @GET("api/attendance/me/recap")
    suspend fun getRecap(
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<AttendanceRecapResponse>

    /** Answers 201 with every day record the submission wrote. */
    @POST("api/attendance/me/submissions")
    suspend fun submit(@Body request: AttendanceSubmissionRequestDto): Response<AttendanceRecordListResponse>

    /**
     * The caller's own [month] (`YYYY-MM`) as rows: one per date, the totals and the school header,
     * which the phone lays out as PDF, Excel or CSV. E-170032 when the caller has no day in it.
     */
    @GET("api/attendance/me/export/rows")
    suspend fun getExportRows(@Query("month") month: String): Response<AttendanceExportRowsResponse>

    /** Withdraws the caller's own submission on [date] (`yyyy-MM-dd`). Answers 204. */
    @DELETE("api/attendance/me/submissions/{date}")
    suspend fun cancelSubmission(@Path("date") date: String): Response<Unit>
}
