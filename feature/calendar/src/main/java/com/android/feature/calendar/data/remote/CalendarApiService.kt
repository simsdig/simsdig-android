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

/** Writes, the impact preview and the target groups need `manage:school-calendar` (KB SG-A-17). */
interface CalendarApiService {

    /** Unpaged: the server bounds the range at 366 days. */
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

    /** [confirm] accepts a change that reaches today or a past date. */
    @DELETE("api/calendar/entries/{entryId}")
    suspend fun deleteEntry(
        @Path("entryId") entryId: String,
        @Query("confirm") confirm: Boolean,
    ): Response<Unit>

    @POST("api/calendar/entries/impact")
    suspend fun previewImpact(@Body body: ImpactRequest): Response<CalendarImpactResponse>

    @GET("api/calendar/target-groups")
    suspend fun getTargetGroups(): Response<TargetGroupListResponse>
}
