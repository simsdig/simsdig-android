package com.android.feature.roombooking.domain.usecase

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Submits a booking request for one time window. [startAt]/[endAt] are ISO-8601 date-times.
 * Emits [Resource.Loading] then the result (the created PENDING bookings, or an error).
 */
class CreateRoomBookingUseCase(
    private val repository: RoomBookingRepository,
) {
    operator fun invoke(
        roomId: String,
        purpose: String,
        startAt: String,
        endAt: String,
    ): Flow<Resource<List<RoomBooking>>> = flow {
        emit(Resource.Loading())
        emit(repository.createBooking(roomId, purpose, startAt, endAt))
    }
}
