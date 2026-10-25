package com.android.feature.roombooking.navigation

object RoomBookingRoutes {
    const val ARG_ROOM_ID = "roomId"

    const val LIST = "room-booking/list"
    const val CREATE = "room-booking/create/{$ARG_ROOM_ID}"

    fun create(roomId: String) = "room-booking/create/$roomId"

    /**
     * Key the create screen sets on the list entry before popping back, so the list lands on
     * "Peminjaman Saya".
     */
    const val RESULT_SHOW_MY_BOOKINGS = "roomBooking_showMyBookings"
}
