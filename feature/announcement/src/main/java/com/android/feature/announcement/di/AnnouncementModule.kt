package com.android.feature.announcement.di

import com.android.feature.announcement.data.remote.AnnouncementApiService
import com.android.feature.announcement.data.repository.AnnouncementRepositoryImpl
import com.android.feature.announcement.domain.repository.AnnouncementRepository
import com.android.feature.announcement.domain.usecase.GetAnnouncementByIdUseCase
import com.android.feature.announcement.domain.usecase.GetAnnouncementBySlugUseCase
import com.android.feature.announcement.domain.usecase.GetAnnouncementsUseCase
import com.android.feature.announcement.ui.detail.AnnouncementDetailViewModel
import com.android.feature.announcement.ui.list.AnnouncementListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val announcementModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(AnnouncementApiService::class.java) }

    single<AnnouncementRepository> { AnnouncementRepositoryImpl(apiService = get()) }

    factory { GetAnnouncementsUseCase(get()) }
    factory { GetAnnouncementBySlugUseCase(get()) }
    factory { GetAnnouncementByIdUseCase(get()) }

    viewModel { AnnouncementListViewModel(get()) }
    viewModel { AnnouncementDetailViewModel(get(), get()) }
}
