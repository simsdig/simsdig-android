package com.android.feature.roombooking.navigation

object RoomBookingRoutes {
    const val ARG_ROOM_ID = "roomId"

    const val LIST = "room-booking/list"
    const val CREATE = "room-booking/create/{$ARG_ROOM_ID}"

    fun create(roomId: String) = "room-booking/create/$roomId"

    /**
     * [androidx.navigation.NavBackStackEntry.savedStateHandle] key the create screen sets (on its
     * *previous* — i.e. the list screen's — entry) right before popping back after a successful
     * booking, so the list screen knows to land on the "Peminjaman Saya" tab instead of whichever
     * tab was showing before.
     */
    const val RESULT_SHOW_MY_BOOKINGS = "roomBooking_showMyBookings"
}
