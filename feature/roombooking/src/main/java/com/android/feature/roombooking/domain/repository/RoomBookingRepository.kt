package com.android.feature.roombooking.domain.repository

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.BookingSlot
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking

interface RoomBookingRepository {

    /** Bookable rooms (cached per short window; [forceRefresh] bypasses the cache). */
    suspend fun getBookableRooms(forceRefresh: Boolean = false): Resource<List<Room>>

    /** The current user's own bookings, newest first (cached; [forceRefresh] bypasses the cache). */
    suspend fun getMyBookings(forceRefresh: Boolean = false): Resource<List<RoomBooking>>

    /**
     * Requests one booking per entry in [slots] (serialised to ISO-8601 in the data layer), and
     * returns the created PENDING bookings. All-or-nothing: a single slot overlapping an approved
     * booking rejects the whole request and nothing is created.
     */
    suspend fun createBooking(
        roomId: String,
        purpose: String,
        slots: List<BookingSlot>,
    ): Resource<List<RoomBooking>>

    /** Cancels the caller's own pending booking; returns the updated booking. */
    suspend fun cancelBooking(bookingId: String): Resource<RoomBooking>
}
