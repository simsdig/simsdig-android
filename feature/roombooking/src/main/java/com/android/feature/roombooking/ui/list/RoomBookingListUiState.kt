package com.android.feature.roombooking.ui.list

import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking

enum class RoomBookingTab { ROOMS, MY_BOOKINGS }

data class RoomBookingListUiState(
    val selectedTab: RoomBookingTab = RoomBookingTab.ROOMS,

    val roomsLoading: Boolean = false,
    val roomsRefreshing: Boolean = false,
    val rooms: List<Room> = emptyList(),
    val roomQuery: String = "",
    val roomsError: String? = null,

    val bookingsLoading: Boolean = false,
    val bookingsRefreshing: Boolean = false,
    val bookings: List<RoomBooking> = emptyList(),
    val statusFilter: BookingStatus? = null,
    val bookingsError: String? = null,

    val selectedBooking: RoomBooking? = null,
    val cancelling: Boolean = false,
) {
    val visibleRooms: List<Room>
        get() = if (roomQuery.isBlank()) {
            rooms
        } else {
            rooms.filter {
                it.name.contains(roomQuery, ignoreCase = true) ||
                    it.buildingName?.contains(roomQuery, ignoreCase = true) == true
            }
        }

    val visibleBookings: List<RoomBooking>
        get() = statusFilter?.let { f -> bookings.filter { it.status == f } } ?: bookings

    val roomsEmpty: Boolean get() = !roomsLoading && roomsError == null && visibleRooms.isEmpty()
    val roomsShowError: Boolean get() = !roomsLoading && roomsError != null && rooms.isEmpty()
    val bookingsEmpty: Boolean get() = !bookingsLoading && bookingsError == null && visibleBookings.isEmpty()
    val bookingsShowError: Boolean get() = !bookingsLoading && bookingsError != null && bookings.isEmpty()
}

sealed interface RoomBookingListEffect {
    data class NavigateToCreate(val roomId: String) : RoomBookingListEffect
    data class ShowToast(val message: String) : RoomBookingListEffect
}
