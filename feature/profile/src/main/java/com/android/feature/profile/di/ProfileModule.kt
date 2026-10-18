package com.android.feature.profile.di

import com.android.feature.profile.data.remote.AccountSecurityApiService
import com.android.feature.profile.data.repository.AccountSecurityRepositoryImpl
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import com.android.feature.profile.domain.usecase.DeletePasskeyUseCase
import com.android.feature.profile.domain.usecase.GetActiveSessionsUseCase
import com.android.feature.profile.domain.usecase.GetLinkedAccountsUseCase
import com.android.feature.profile.domain.usecase.GetLoginHistoryUseCase
import com.android.feature.profile.domain.usecase.GetPasskeysUseCase
import com.android.feature.profile.domain.usecase.RenamePasskeyUseCase
import com.android.feature.profile.domain.usecase.RevokeOtherSessionsUseCase
import com.android.feature.profile.domain.usecase.RevokeSessionUseCase
import com.android.feature.profile.ui.changepassword.ChangePasswordViewModel
import com.android.feature.profile.ui.edit.EditProfileViewModel
import com.android.feature.profile.ui.loginhistory.LoginHistoryViewModel
import com.android.feature.profile.ui.main.ProfileViewModel
import com.android.feature.profile.ui.security.AccountSecurityViewModel
import com.android.feature.profile.ui.settings.SettingsViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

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

    // Keamanan Akun (SG-13) — Core's /api/users/me/... routes on the shared Retrofit, which carries the
    // school's base URL and the OAuth access token.
    single { get<Retrofit>(qualifier = named("retrofit")).create(AccountSecurityApiService::class.java) }

    single<AccountSecurityRepository> { AccountSecurityRepositoryImpl(apiService = get()) }

    factory { GetActiveSessionsUseCase(get()) }
    factory { RevokeSessionUseCase(get()) }
    factory { RevokeOtherSessionsUseCase(get()) }
    factory { GetPasskeysUseCase(get()) }
    factory { RenamePasskeyUseCase(get()) }
    factory { DeletePasskeyUseCase(get()) }
    factory { GetLinkedAccountsUseCase(get()) }
    factory { GetLoginHistoryUseCase(get()) }

    viewModel {
        AccountSecurityViewModel(
            getActiveSessions = get(),
            revokeSession = get(),
            revokeOtherSessions = get(),
            getPasskeys = get(),
            renamePasskey = get(),
            deletePasskey = get(),
            getLinkedAccounts = get(),
            signOutUseCase = get(),
            sessionRepository = get(),
        )
    }

    viewModel { LoginHistoryViewModel(get()) }
}
