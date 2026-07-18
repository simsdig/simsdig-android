package com.android.feature.auth.di

import com.android.feature.auth.ui.login.LoginViewModel
import com.android.feature.auth.ui.school.SchoolSelectionViewModel
import com.android.feature.auth.ui.splash.SplashViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

/**
 * Auth feature DI. Only the three auth ViewModels live here — their session/user dependencies
 * (GetSessionUseCase, SessionRepository, GetCurrentUserUseCase) resolve from the already-registered
 * shared kernel modules (`sessionModule` in :core:common.session.di, `userModule` in
 * :core:common.user.di). No auth-only repository/use case exists outside that kernel.
 */
val authModule = module {
    viewModel { SplashViewModel(get(), get()) }
    viewModel { LoginViewModel(get(), get(), get()) }
    viewModel { SchoolSelectionViewModel(get(), get()) }
}
