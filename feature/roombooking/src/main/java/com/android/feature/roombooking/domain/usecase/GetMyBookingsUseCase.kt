package com.android.feature.roombooking.domain.usecase

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Emits the current user's bookings, preceded by a [Resource.Loading] tick. */
class GetMyBookingsUseCase(
    private val repository: RoomBookingRepository,
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<RoomBooking>>> = flow {
        emit(Resource.Loading())
        emit(repository.getMyBookings(forceRefresh))
    }
}
