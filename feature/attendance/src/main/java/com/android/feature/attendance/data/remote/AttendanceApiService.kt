package com.android.feature.attendance.data.remote

import com.android.feature.attendance.data.remote.dto.ClockRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceResponse
import com.android.feature.attendance.data.remote.dto.AttendanceTodayResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSummaryResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSettingsResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface AttendanceApiService {

    @POST("api/attendance/check-in")
    suspend fun clockIn(
        @Body request: ClockRequestDto
    ): Response<AttendanceResponse>

    @POST("api/attendance/check-out")
    suspend fun clockOut(
        @Body request: ClockRequestDto
    ): Response<AttendanceResponse>

    @GET("api/attendance/history")
    suspend fun getAttendanceRecords(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 10,
        @Query("month") month: Int? = null,
        @Query("year") year: Int? = null
    ): Response<AttendanceListResponse>

    @GET("api/attendance/today")
    suspend fun getTodayAttendance(): Response<AttendanceTodayResponse>

    @GET("api/attendance/summary")
    suspend fun getAttendanceSummary(
        @Query("period") period: String = "30d"
    ): Response<AttendanceSummaryResponse>

    @GET("api/settings/attendance")
    suspend fun getAttendanceSettings(): Response<AttendanceSettingsResponse>
}
