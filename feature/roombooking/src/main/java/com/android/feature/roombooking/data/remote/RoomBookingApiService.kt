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

/**
 * "Facilities & Room Booking" endpoints. Paths carry the deployment `api/` prefix (the OpenAPI docs
 * declare bare `/facility/...` with empty `servers`, and every other service in this app is called
 * as `api/...`).
 */
interface RoomBookingApiService {

    /** Bookable rooms. The nested `building`/`location` names are used instead of the admin-only
     *  `/facility/locations` + `/facility/buildings` list endpoints. */
    @GET("api/facility/rooms")
    suspend fun getRooms(
        @Query("bookable") bookable: Boolean = true,
        @Query("limit") limit: Int = 100,
        @Query("sortBy") sortBy: String = "name",
        @Query("sortOrder") sortOrder: String = "asc",
    ): Response<RoomListResponse>

    /** The caller's own bookings (`mine=true`), newest first. */
    @GET("api/facility/room-bookings")
    suspend fun getMyBookings(
        @Query("mine") mine: Boolean = true,
        @Query("limit") limit: Int = 100,
        @Query("sortBy") sortBy: String = "createdAt",
        @Query("sortOrder") sortOrder: String = "desc",
    ): Response<BookingListResponse>

    /** Requests a booking. Returns the created (PENDING) bookings; 409 on overlap with an approved one. */
    @POST("api/facility/room-bookings")
    suspend fun createBooking(@Body request: CreateBookingRequest): Response<BookingListResponse>

    /** Acts on a booking (booker use: `{ "action": "cancel" }` on an own PENDING booking). */
    @POST("api/facility/room-bookings/{bookingId}/actions")
    suspend fun performAction(
        @Path("bookingId") bookingId: String,
        @Body request: BookingActionRequest,
    ): Response<BookingActionResponse>
}
