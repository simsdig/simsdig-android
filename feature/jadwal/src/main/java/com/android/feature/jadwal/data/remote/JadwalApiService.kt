package com.android.feature.jadwal.data.remote

import com.android.feature.jadwal.data.remote.dto.AcademicPeriodListResponse
import com.android.feature.jadwal.data.remote.dto.ScheduleListResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface JadwalApiService {

    @GET("api/schedules")
    suspend fun getSchedules(
        @Query("academicPeriodId") academicPeriodId: String? = null,
        @Query("classId") classId: String? = null,
        @Query("teacherId") teacherId: String? = null,
        @Query("dayOfWeek") dayOfWeek: Int? = null,
    ): Response<ScheduleListResponse>

    @GET("api/academic-periods")
    suspend fun getAcademicPeriods(): Response<AcademicPeriodListResponse>
}
