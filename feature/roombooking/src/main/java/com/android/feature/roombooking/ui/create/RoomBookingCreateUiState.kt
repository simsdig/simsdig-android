package com.android.feature.roombooking.ui.create

import com.android.feature.roombooking.domain.model.Room

data class RoomBookingCreateUiState(
    val loadingRooms: Boolean = false,
    val rooms: List<Room> = emptyList(),
    val selectedRoom: Room? = null,

    val startDate: String = "",  // yyyy-MM-dd
    val startTime: String = "",  // HH:mm
    val endDate: String = "",    // yyyy-MM-dd
    val endTime: String = "",    // HH:mm
    val purpose: String = "",

    val submitting: Boolean = false,

    val roomError: String? = null,
    val startDateError: String? = null,
    val startTimeError: String? = null,
    val endDateError: String? = null,
    val endTimeError: String? = null,
    val purposeError: String? = null,

    val loadError: String? = null,
) {
    val canSubmit: Boolean
        get() = !submitting &&
            selectedRoom != null &&
            startDate.isNotBlank() &&
            startTime.isNotBlank() &&
            endDate.isNotBlank() &&
            endTime.isNotBlank() &&
            purpose.isNotBlank()
}

sealed interface RoomBookingCreateEffect {
    data object NavigateToBookings : RoomBookingCreateEffect
    data class ShowToast(val message: String) : RoomBookingCreateEffect
}
