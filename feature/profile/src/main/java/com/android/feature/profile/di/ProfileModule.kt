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

val profileModule = module {
    viewModel {
        ProfileViewModel(get(), get(), get())
    }

    viewModel {
        EditProfileViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get())
    }

    viewModel {
        SettingsViewModel(get(), get())
    }

    viewModel {
        ChangePasswordViewModel(get())
    }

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
