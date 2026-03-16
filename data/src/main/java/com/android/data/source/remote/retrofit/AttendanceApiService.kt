package com.android.data.source.remote.retrofit

import com.android.data.source.remote.dto.request.ClockRequestDto
import com.android.data.source.remote.dto.response.AttendanceListResponse
import com.android.data.source.remote.dto.response.AttendanceResponse
import com.android.data.source.remote.dto.response.AttendanceSummaryResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface AttendanceApiService {

    @POST("api/attendance/clock-in")
    suspend fun clockIn(
        @Body request: ClockRequestDto
    ): Response<AttendanceResponse>

    @POST("api/attendance/clock-out")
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
    suspend fun getTodayAttendance(): Response<AttendanceResponse>

    @GET("api/attendance/summary")
    suspend fun getAttendanceSummary(
        @Query("period") period: String = "30d"
    ): Response<AttendanceSummaryResponse>
}
