package com.android.feature.roombooking.domain.usecase

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Cancels the caller's own pending booking. Emits [Resource.Loading] then the result. */
class CancelRoomBookingUseCase(
    private val repository: RoomBookingRepository,
) {
    operator fun invoke(bookingId: String): Flow<Resource<RoomBooking>> = flow {
        emit(Resource.Loading())
        emit(repository.cancelBooking(bookingId))
    }
}
