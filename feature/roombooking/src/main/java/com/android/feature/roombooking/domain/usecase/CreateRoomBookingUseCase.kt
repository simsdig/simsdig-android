package com.android.feature.roombooking.domain.usecase

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.BookingSlot
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Submits a booking request covering every window in [slots] — one PENDING booking is created per
 * slot. Emits [Resource.Loading] then the result (the created bookings, or an error).
 */
class CreateRoomBookingUseCase(
    private val repository: RoomBookingRepository,
) {
    operator fun invoke(
        roomId: String,
        purpose: String,
        slots: List<BookingSlot>,
    ): Flow<Resource<List<RoomBooking>>> = flow {
        emit(Resource.Loading())
        emit(repository.createBooking(roomId, purpose, slots))
    }
}
