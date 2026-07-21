package com.android.feature.roombooking.domain.repository

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking

interface RoomBookingRepository {

    /** Bookable rooms (cached per short window; [forceRefresh] bypasses the cache). */
    suspend fun getBookableRooms(forceRefresh: Boolean = false): Resource<List<Room>>

    /** The current user's own bookings, newest first (cached; [forceRefresh] bypasses the cache). */
    suspend fun getMyBookings(forceRefresh: Boolean = false): Resource<List<RoomBooking>>

    /**
     * Requests a booking for a single time window. [startAt]/[endAt] are ISO-8601 date-times.
     * Returns the created (PENDING) bookings. A slot overlapping an approved booking fails the
     * whole request (HTTP 409).
     */
    suspend fun createBooking(
        roomId: String,
        purpose: String,
        startAt: String,
        endAt: String,
    ): Resource<List<RoomBooking>>

    /** Cancels the caller's own pending booking; returns the updated booking. */
    suspend fun cancelBooking(bookingId: String): Resource<RoomBooking>
}
