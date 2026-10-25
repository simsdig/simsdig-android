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

    @POST("api/attendance/me/submissions")
    suspend fun submit(@Body request: AttendanceSubmissionRequestDto): Response<AttendanceRecordListResponse>

    @GET("api/attendance/me/export/rows")
    suspend fun getExportRows(@Query("month") month: String): Response<AttendanceExportRowsResponse>

    @DELETE("api/attendance/me/submissions/{date}")
    suspend fun cancelSubmission(@Path("date") date: String): Response<Unit>
}
