package com.android.feature.profile.di

import com.android.feature.profile.ui.changepassword.ChangePasswordViewModel
import com.android.feature.profile.ui.edit.EditProfileViewModel
import com.android.feature.profile.ui.main.ProfileViewModel
import com.android.feature.profile.ui.settings.SettingsViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

/**
 * Koin wiring for the profile feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Consumes the shared kernel (session/user/settings/upload and the wilayah stack in
 * `locationModule`) from :core:common — no compile dependency on :data / :domain / :core:network.
 * Preserves the exact constructor graph the two ViewModels had while registered in :app.
 */
val profileModule = module {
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

    // Change-password ViewModel — uses the shared kernel's ChangePasswordUseCase. Nothing to store
    // afterwards since SG-4: Core's route keeps the calling session alive.
    viewModel {
        ChangePasswordViewModel(get())
    }
}
