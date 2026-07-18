package com.android.feature.announcement.di

import com.android.feature.announcement.data.remote.AnnouncementApiService
import com.android.feature.announcement.data.repository.AnnouncementRepositoryImpl
import com.android.feature.announcement.domain.repository.AnnouncementRepository
import com.android.feature.announcement.domain.usecase.GetAnnouncementBySlugUseCase
import com.android.feature.announcement.domain.usecase.GetAnnouncementsUseCase
import com.android.feature.announcement.ui.detail.AnnouncementDetailViewModel
import com.android.feature.announcement.ui.list.AnnouncementListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the announcement feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared Retrofit built by :core:network via the runtime qualifier `named("retrofit")`,
 * so the feature never builds its own Retrofit/OkHttp and inherits dynamic base-URL routing +
 * bearer auth for free — no compile dependency on :data or :core:network.
 */
val announcementModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(AnnouncementApiService::class.java) }

    single<AnnouncementRepository> { AnnouncementRepositoryImpl(apiService = get()) }

    factory { GetAnnouncementsUseCase(get()) }
    factory { GetAnnouncementBySlugUseCase(get()) }

    viewModel { AnnouncementListViewModel(get()) }
    viewModel { AnnouncementDetailViewModel(get()) }
}
