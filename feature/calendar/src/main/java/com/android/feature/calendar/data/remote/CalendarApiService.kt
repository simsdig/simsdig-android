package com.android.feature.calendar.data.remote

import com.android.feature.calendar.data.remote.dto.SchoolCalendarListResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Backend cap for `limit` on every paginated list route (`PaginationQuerySchema`); anything larger
 * is a 400. Sent explicitly because the server default is `10` — a busy month has more entries
 * than that, and the extras would silently never reach the grid.
 */
private const val MAX_PAGE_LIMIT = 1000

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
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<SchoolCalendarListResponse>
}
