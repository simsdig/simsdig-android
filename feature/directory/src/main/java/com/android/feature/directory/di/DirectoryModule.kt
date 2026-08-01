package com.android.feature.directory.di

import com.android.feature.directory.data.remote.DirectoryApiService
import com.android.feature.directory.data.repository.DirectoryRepositoryImpl
import com.android.feature.directory.domain.repository.DirectoryRepository
import com.android.feature.directory.domain.usecase.GetDirectoryPeopleUseCase
import com.android.feature.directory.domain.usecase.GetDirectoryPersonDetailUseCase
import com.android.feature.directory.ui.detail.DirectoryDetailViewModel
import com.android.feature.directory.ui.list.DirectoryListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the Direktori Pengguna (Siswa / Guru / Tendik) admin feature. Aggregated by :app
 * in [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared network bean via the runtime qualifier `named("retrofit")` — the feature never
 * builds its own Retrofit/OkHttp and inherits dynamic base-URL routing + bearer auth for free.
 */
val directoryModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(DirectoryApiService::class.java) }

    single<DirectoryRepository> { DirectoryRepositoryImpl(api = get(), gson = get()) }

    factory { GetDirectoryPeopleUseCase(get()) }
    factory { GetDirectoryPersonDetailUseCase(get()) }

    viewModel { DirectoryListViewModel(get()) }
    viewModel { DirectoryDetailViewModel(getPersonDetail = get(), sessionRepository = get()) }
}
