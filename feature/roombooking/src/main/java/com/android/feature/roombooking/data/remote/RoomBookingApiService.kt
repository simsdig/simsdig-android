package com.android.feature.roombooking.data.remote

import com.android.feature.roombooking.data.remote.dto.BookingActionRequest
import com.android.feature.roombooking.data.remote.dto.BookingActionResponse
import com.android.feature.roombooking.data.remote.dto.BookingListResponse
import com.android.feature.roombooking.data.remote.dto.CreateBookingRequest
import com.android.feature.roombooking.data.remote.dto.RoomListResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Paths carry the deployment `api/` prefix; the OpenAPI docs declare bare `/facility/...`. */
interface RoomBookingApiService {

    /** Uses the nested `building`/`location` names: the list endpoints are admin-only. */
    @GET("api/facility/rooms")
    suspend fun getRooms(
        @Query("bookable") bookable: Boolean = true,
        @Query("limit") limit: Int = 100,
        @Query("sortBy") sortBy: String = "name",
        @Query("sortOrder") sortOrder: String = "asc",
    ): Response<RoomListResponse>

    /** Core honours [mine] only for `manage:facility`, so others also get other people's bookings. 1000 is its largest page. */
    @GET("api/facility/room-bookings")
    suspend fun getMyBookings(
        @Query("mine") mine: Boolean = true,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 1000,
        @Query("sortBy") sortBy: String = "createdAt",
        @Query("sortOrder") sortOrder: String = "desc",
    ): Response<BookingListResponse>

    @POST("api/facility/room-bookings")
    suspend fun createBooking(@Body request: CreateBookingRequest): Response<BookingListResponse>

    @POST("api/facility/room-bookings/{bookingId}/actions")
    suspend fun performAction(
        @Path("bookingId") bookingId: String,
        @Body request: BookingActionRequest,
    ): Response<BookingActionResponse>
}
