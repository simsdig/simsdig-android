package com.android.feature.roombooking.di

import com.android.core.common.session.SessionRepository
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
    single { get<Retrofit>(qualifier = named("retrofit")).create(RoomBookingApiService::class.java) }

    single<RoomBookingRepository> {
        val sessionRepository = get<SessionRepository>()
        RoomBookingRepositoryImpl(
            apiService = get(),
            currentUserId = { sessionRepository.getCachedUserId() },
        )
    }

    factory { GetBookableRoomsUseCase(get()) }
    factory { GetMyBookingsUseCase(get()) }
    factory { CreateRoomBookingUseCase(get()) }
    factory { CancelRoomBookingUseCase(get()) }

    viewModel { RoomBookingListViewModel(get(), get(), get()) }
    viewModel { RoomBookingCreateViewModel(get(), get()) }
}
