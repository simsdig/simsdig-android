package com.android.feature.jadwal.di

import com.android.feature.jadwal.data.remote.JadwalApiService
import com.android.feature.jadwal.data.repository.JadwalRepositoryImpl
import com.android.feature.jadwal.domain.repository.JadwalRepository
import com.android.feature.jadwal.domain.usecase.GetSchedulesUseCase
import com.android.feature.jadwal.ui.jadwal.JadwalViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val jadwalModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(JadwalApiService::class.java) }

    single<JadwalRepository> { JadwalRepositoryImpl(apiService = get()) }

    factory { GetSchedulesUseCase(get()) }

    viewModel { JadwalViewModel(get()) }
}
