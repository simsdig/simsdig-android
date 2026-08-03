package com.android.feature.jadwal.data.remote

import com.android.feature.jadwal.data.remote.dto.AcademicPeriodListResponse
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
     * Every filter is optional and the route applies none by default: unfiltered it returns the
     * whole school's timetable across *every* academic period (repository hard cap `take: 2000`, no
     * pagination). The caller is responsible for narrowing it — see
     * [com.android.feature.jadwal.data.repository.JadwalRepositoryImpl], which passes the active
     * period plus the caller's own [classId] / [teacherId] the same way `GET api/calendar` resolves
     * them server-side (AND-87).
     */
    @GET("api/schedules")
    suspend fun getSchedules(
        @Query("academicPeriodId") academicPeriodId: String? = null,
        @Query("classId") classId: String? = null,
        @Query("teacherId") teacherId: String? = null,
        @Query("dayOfWeek") dayOfWeek: Int? = null,
    ): Response<ScheduleListResponse>

    /**
     * Academic periods, newest first. Authenticated read with no permission gate (it only feeds
     * pickers and filters). Read here purely to learn which period `isActive`, so the timetable
     * doesn't stack last semester's periods on top of this one's.
     */
    @GET("api/academic-periods")
    suspend fun getAcademicPeriods(): Response<AcademicPeriodListResponse>
}
