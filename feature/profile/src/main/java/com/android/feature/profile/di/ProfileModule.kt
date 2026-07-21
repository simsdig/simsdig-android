package com.android.feature.profile.di

import com.android.feature.profile.data.remote.LocationApiService
import com.android.feature.profile.data.repository.LocationRepositoryImpl
import com.android.feature.profile.domain.repository.LocationRepository
import com.android.feature.profile.domain.usecase.location.GetCountriesUseCase
import com.android.feature.profile.domain.usecase.location.GetDistrictsUseCase
import com.android.feature.profile.domain.usecase.location.GetProvincesUseCase
import com.android.feature.profile.domain.usecase.location.GetRegenciesUseCase
import com.android.feature.profile.domain.usecase.location.GetVillagesUseCase
import com.android.feature.profile.ui.changepassword.ChangePasswordViewModel
import com.android.feature.profile.ui.edit.EditProfileViewModel
import com.android.feature.profile.ui.main.ProfileViewModel
import com.android.feature.profile.ui.settings.SettingsViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the profile feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared Retrofit built by :core:network via the runtime qualifier `named("retrofit")`,
 * and consumes the shared kernel (session/user/settings/upload) from :core:common — no compile
 * dependency on :data / :domain / :core:network. Preserves the exact constructor graph the two
 * ViewModels had while registered in :app.
 */
val profileModule = module {
    // Location layer (profile-only) — moved out of :data / :domain.
    single { get<Retrofit>(qualifier = named("retrofit")).create(LocationApiService::class.java) }
    single<LocationRepository> { LocationRepositoryImpl(apiService = get()) }

    factory { GetProvincesUseCase(get()) }
    factory { GetRegenciesUseCase(get()) }
    factory { GetDistrictsUseCase(get()) }
    factory { GetVillagesUseCase(get()) }
    factory { GetCountriesUseCase(get()) }

    // ViewModels — same dependency graph they had in :app's ViewModelModule.
    viewModel {
        ProfileViewModel(get(), get(), get())
    }

    viewModel {
        EditProfileViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get())
    }

    viewModel {
        SettingsViewModel(get(), get())
    }

    // Change-password ViewModel — uses the shared kernel's ChangePasswordUseCase + SessionRepository.
    viewModel {
        ChangePasswordViewModel(get(), get())
    }
}
