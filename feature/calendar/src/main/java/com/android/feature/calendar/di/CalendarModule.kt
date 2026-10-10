package com.android.feature.calendar.di

import com.android.feature.calendar.data.remote.CalendarApiService
import com.android.feature.calendar.data.repository.CalendarRepositoryImpl
import com.android.feature.calendar.domain.repository.CalendarRepository
import com.android.feature.calendar.domain.usecase.DeleteEntryUseCase
import com.android.feature.calendar.domain.usecase.GetEntryUseCase
import com.android.feature.calendar.domain.usecase.GetMonthEntriesUseCase
import com.android.feature.calendar.domain.usecase.GetTargetGroupsUseCase
import com.android.feature.calendar.domain.usecase.PreviewImpactUseCase
import com.android.feature.calendar.domain.usecase.SaveEntryUseCase
import com.android.feature.calendar.ui.calendar.CalendarViewModel
import com.android.feature.calendar.ui.form.EntryFormViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val calendarModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(CalendarApiService::class.java) }

    single<CalendarRepository> { CalendarRepositoryImpl(apiService = get()) }

    factory { GetMonthEntriesUseCase(get()) }
    factory { GetEntryUseCase(get()) }
    factory { GetTargetGroupsUseCase(get()) }
    factory { PreviewImpactUseCase(get()) }
    factory { SaveEntryUseCase(get()) }
    factory { DeleteEntryUseCase(get()) }

    viewModel {
        CalendarViewModel(
            savedStateHandle = get(),
            getMonthEntries = get(),
            previewImpact = get(),
            deleteEntry = get(),
            sessionRepository = get(),
        )
    }

    viewModel {
        EntryFormViewModel(
            savedStateHandle = get(),
            getEntry = get(),
            getTargetGroups = get(),
            previewImpact = get(),
            saveEntry = get(),
        )
    }
}
