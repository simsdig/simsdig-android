package com.android.feature.roombooking.ui.create

import com.android.feature.roombooking.domain.model.Room

data class RoomBookingCreateUiState(
    val loadingRooms: Boolean = false,
    val rooms: List<Room> = emptyList(),
    val selectedRoom: Room? = null,

    // A booking is one continuous span from (startDate, startTime) to (endDate, endTime) — the
    // room is considered occupied the whole way through, including any nights in between.
    val startDate: String = "",  // yyyy-MM-dd
    val startTime: String = "",  // HH:mm
    val endDate: String = "",    // yyyy-MM-dd
    val endTime: String = "",    // HH:mm
    val purpose: String = "",

    val submitting: Boolean = false,

    // Per-field validation messages (null = valid).
    val roomError: String? = null,
    val startDateError: String? = null,
    val startTimeError: String? = null,
    val endDateError: String? = null,
    val endTimeError: String? = null,
    val purposeError: String? = null,

    /** Blocking error when the room list couldn't load (no rooms to pick). */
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

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface RoomBookingCreateEffect {
    /** Booking created: pop back to the list and land on the "Peminjaman Saya" tab. */
    data object NavigateToBookings : RoomBookingCreateEffect
    data class ShowToast(val message: String) : RoomBookingCreateEffect
}
