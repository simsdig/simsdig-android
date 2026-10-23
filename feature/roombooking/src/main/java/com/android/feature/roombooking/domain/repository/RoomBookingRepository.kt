package com.android.feature.roombooking.domain.repository

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.BookingSlot
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking

interface RoomBookingRepository {

    suspend fun getBookableRooms(forceRefresh: Boolean = false): Resource<List<Room>>

    suspend fun getMyBookings(forceRefresh: Boolean = false): Resource<List<RoomBooking>>

    /** All-or-nothing: one slot overlapping an approved booking rejects the whole request. */
    suspend fun createBooking(
        roomId: String,
        purpose: String,
        slots: List<BookingSlot>,
    ): Resource<List<RoomBooking>>

    suspend fun cancelBooking(bookingId: String): Resource<RoomBooking>
}
