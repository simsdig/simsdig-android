package com.android.feature.calendar.data.remote

import com.android.feature.calendar.data.remote.dto.SchoolCalendarListResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface CalendarApiService {

    /**
     * School-calendar entries in a date range (CR-154).
     * Dates are ISO `yyyy-MM-dd`. `type` is left unset here so every kind (holidays + events) is
     * returned; the client filters/labels by type locally.
     */
    @GET("api/school-calendar")
    suspend fun getEntries(
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String,
        @Query("type") type: String? = null,
    ): Response<SchoolCalendarListResponse>
}
