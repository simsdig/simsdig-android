package com.android.feature.calendar.data.remote

import com.android.feature.calendar.data.remote.dto.CalendarEntryListResponse
import com.android.feature.calendar.data.remote.dto.CalendarEntryResponse
import com.android.feature.calendar.data.remote.dto.CalendarImpactResponse
import com.android.feature.calendar.data.remote.dto.CreateEntryRequest
import com.android.feature.calendar.data.remote.dto.ImpactRequest
import com.android.feature.calendar.data.remote.dto.TargetGroupListResponse
import com.android.feature.calendar.data.remote.dto.UpdateEntryRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The school calendar on the SG-141 contract (KB SG-A-17). Reads need a session only; every write,
 * the impact preview and the target groups need `manage:school-calendar`.
 */
interface CalendarApiService {

    /**
     * Every entry with at least one date inside [from]..[to] (`yyyy-MM-dd`, inclusive). Unpaged:
     * the server bounds the range at 366 days instead, so there is no page size to forget.
     */
    @GET("api/calendar/entries")
    suspend fun getEntries(
        @Query("from") from: String,
        @Query("to") to: String,
    ): Response<CalendarEntryListResponse>

    @GET("api/calendar/entries/{entryId}")
    suspend fun getEntry(@Path("entryId") entryId: String): Response<CalendarEntryResponse>

    @POST("api/calendar/entries")
    suspend fun createEntry(@Body body: CreateEntryRequest): Response<CalendarEntryResponse>

    @PATCH("api/calendar/entries/{entryId}")
    suspend fun updateEntry(
        @Path("entryId") entryId: String,
        @Body body: UpdateEntryRequest,
    ): Response<CalendarEntryResponse>

    /** 204 on success. [confirm] accepts a change that reaches today or a past date. */
    @DELETE("api/calendar/entries/{entryId}")
    suspend fun deleteEntry(
        @Path("entryId") entryId: String,
        @Query("confirm") confirm: Boolean,
    ): Response<Unit>

    @POST("api/calendar/entries/impact")
    suspend fun previewImpact(@Body body: ImpactRequest): Response<CalendarImpactResponse>

    /** The attendance groups a Libur can target: those that follow the school calendar. */
    @GET("api/calendar/target-groups")
    suspend fun getTargetGroups(): Response<TargetGroupListResponse>
}
