package com.android.feature.roombooking.domain.usecase

import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Emits the bookable rooms, preceded by a [Resource.Loading] tick. */
class GetBookableRoomsUseCase(
    private val repository: RoomBookingRepository,
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<Room>>> = flow {
        emit(Resource.Loading())
        emit(repository.getBookableRooms(forceRefresh))
    }
}
