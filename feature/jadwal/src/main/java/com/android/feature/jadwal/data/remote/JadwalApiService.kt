package com.android.feature.jadwal.data.remote

import com.android.feature.jadwal.data.remote.dto.ScheduleListResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface JadwalApiService {

    /**
     * Class timetable entries. Requires `read:schedule`: the endpoint documents "Requires
     * authenticated session. Requires `read:schedule` permission", so the Jadwal tile and Home's
     * schedule widget both gate on it. (An earlier note here read that CR-553 retired the
     * permission outright — the published contract says otherwise, so the gate follows the
     * contract. If a role that should see Jadwal is missing the tile, check that the role
     * actually carries `read:schedule` before changing this.)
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
