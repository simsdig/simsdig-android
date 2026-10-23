package com.android.feature.directory.di

import com.android.feature.directory.data.remote.DirectoryApiService
import com.android.feature.directory.data.repository.DirectoryRepositoryImpl
import com.android.feature.directory.domain.DirectoryChangeSignal
import com.android.feature.directory.domain.repository.DirectoryRepository
import com.android.feature.directory.domain.usecase.GetDirectoryPeopleUseCase
import com.android.feature.directory.domain.usecase.GetDirectoryPersonDetailUseCase
import com.android.feature.directory.domain.usecase.UpdateDirectoryPersonUseCase
import com.android.feature.directory.ui.detail.DirectoryDetailViewModel
import com.android.feature.directory.ui.edit.DirectoryEditViewModel
import com.android.feature.directory.ui.list.DirectoryListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val directoryModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(DirectoryApiService::class.java) }

    single<DirectoryRepository> { DirectoryRepositoryImpl(api = get(), gson = get()) }

    // Singleton on purpose: the list, the detail screen and the edit form each hold their own
    // ViewModel, and this is the only thing that ties a save on one to a refetch on the others.
    single { DirectoryChangeSignal() }

    factory { GetDirectoryPeopleUseCase(get()) }
    factory { GetDirectoryPersonDetailUseCase(get()) }
    factory { UpdateDirectoryPersonUseCase(get()) }

    viewModel { DirectoryListViewModel(getDirectoryPeople = get(), changes = get()) }
    viewModel {
        DirectoryDetailViewModel(
            getPersonDetail = get(),
            sessionRepository = get(),
            changes = get(),
        )
    }
    viewModel {
        DirectoryEditViewModel(
            getPersonDetail = get(),
            updatePerson = get(),
            sessionRepository = get(),
            getProvinces = get(),
            getRegencies = get(),
            getDistricts = get(),
            getVillages = get(),
            getCountries = get(),
            changes = get(),
        )
    }
}
