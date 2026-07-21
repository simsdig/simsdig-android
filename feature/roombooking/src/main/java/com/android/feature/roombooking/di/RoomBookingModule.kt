package com.android.feature.roombooking.di

import com.android.feature.roombooking.data.remote.RoomBookingApiService
import com.android.feature.roombooking.data.repository.RoomBookingRepositoryImpl
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import com.android.feature.roombooking.domain.usecase.CancelRoomBookingUseCase
import com.android.feature.roombooking.domain.usecase.CreateRoomBookingUseCase
import com.android.feature.roombooking.domain.usecase.GetBookableRoomsUseCase
import com.android.feature.roombooking.domain.usecase.GetMyBookingsUseCase
import com.android.feature.roombooking.ui.create.RoomBookingCreateViewModel
import com.android.feature.roombooking.ui.list.RoomBookingListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val roomBookingModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(RoomBookingApiService::class.java) }

    single<RoomBookingRepository> { RoomBookingRepositoryImpl(apiService = get()) }

    factory { GetBookableRoomsUseCase(get()) }
    factory { GetMyBookingsUseCase(get()) }
    factory { CreateRoomBookingUseCase(get()) }
    factory { CancelRoomBookingUseCase(get()) }

    // Args: getBookableRooms, getMyBookings, cancelBooking
    viewModel { RoomBookingListViewModel(get(), get(), get()) }
    // Args: getBookableRooms, createBooking
    viewModel { RoomBookingCreateViewModel(get(), get()) }
}
