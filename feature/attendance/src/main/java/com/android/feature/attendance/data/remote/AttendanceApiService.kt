package com.android.feature.attendance.data.remote

import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendancePunchRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface AttendanceApiService {

    @GET("api/attendance/me/config")
    suspend fun getConfig(): Response<AttendanceConfigResponse>

    @POST("api/attendance/me/check-in")
    suspend fun checkIn(@Body request: AttendancePunchRequestDto): Response<AttendanceRecordResponse>

    @POST("api/attendance/me/check-out")
    suspend fun checkOut(@Body request: AttendancePunchRequestDto): Response<AttendanceRecordResponse>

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
}
