package com.android.data.source.remote.retrofit

import com.android.data.source.remote.dto.request.ClockRequestDto
import com.android.data.source.remote.dto.response.AttendanceListResponse
import com.android.data.source.remote.dto.response.AttendanceResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AttendanceApiService {

    @POST("api/attendance/clock-in")
    suspend fun clockIn(
        @Body request: ClockRequestDto
    ): Response<AttendanceResponse>

    @POST("api/attendance/clock-out")
    suspend fun clockOut(
        @Body request: ClockRequestDto
    ): Response<AttendanceResponse>

    @GET("api/attendance")
    suspend fun getAttendanceRecords(): Response<AttendanceListResponse>
}
