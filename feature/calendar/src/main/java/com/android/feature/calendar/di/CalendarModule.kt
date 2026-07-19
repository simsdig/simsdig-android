package com.android.feature.calendar.di

import com.android.feature.calendar.data.remote.CalendarApiService
import com.android.feature.calendar.data.repository.CalendarRepositoryImpl
import com.android.feature.calendar.domain.repository.CalendarRepository
import com.android.feature.calendar.domain.usecase.GetCalendarEntriesUseCase
import com.android.feature.calendar.ui.calendar.CalendarViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val calendarModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(CalendarApiService::class.java) }

    single<CalendarRepository> { CalendarRepositoryImpl(apiService = get()) }

    factory { GetCalendarEntriesUseCase(get()) }

    viewModel { CalendarViewModel(get()) }
}
