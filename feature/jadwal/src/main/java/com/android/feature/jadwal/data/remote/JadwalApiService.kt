package com.android.feature.jadwal.data.remote

import com.android.feature.jadwal.data.remote.dto.ScheduleListResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface JadwalApiService {

    /**
     * Class timetable entries. Authenticated read with **no** permission gate — `read:schedule` was
     * pruned from every role server-side and only `manage:schedule` survives, timetables and lesson
     * hours being reference data anyone signed in may look up. So neither the Jadwal tile nor Home's
     * schedule widget gates on anything (AND-79).
     *
     * All filters are optional; left unset here so the whole readable timetable is
     * returned and the client filters (by day / class) locally. If the backend later
     * exposes a "my schedule" scope, pass [classId] / [teacherId] / [academicPeriodId].
     */
    @GET("api/schedules")
    suspend fun getSchedules(
        @Query("academicPeriodId") academicPeriodId: String? = null,
        @Query("classId") classId: String? = null,
        @Query("teacherId") teacherId: String? = null,
        @Query("dayOfWeek") dayOfWeek: Int? = null,
    ): Response<ScheduleListResponse>
}
