package com.android.feature.auth.di

import com.android.feature.auth.BuildConfig
import com.android.feature.auth.ui.login.LoginViewModel
import com.android.feature.auth.ui.login.google.GoogleIdTokenClient
import com.android.feature.auth.ui.login.google.GoogleLegacySignInClient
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
    // Credential Manager helper for native Google sign-in (serverClientId = WEB OAuth client ID).
    single { GoogleIdTokenClient(BuildConfig.GOOGLE_WEB_CLIENT_ID) }
    // Legacy play-services-auth fallback for OEM builds where Credential Manager finds no provider
    // (see GoogleLegacySignInClient).
    single { GoogleLegacySignInClient(BuildConfig.GOOGLE_WEB_CLIENT_ID) }

    // The trailing PushTokenLifecycle on each is bound by :core:notification's `notificationModule`
    // (AND-97): every path that confirms a live session registers this device's FCM token.
    viewModel { SplashViewModel(get(), get(), get()) }
    viewModel { LoginViewModel(get(), get(), get(), get(), get()) }
    viewModel { SchoolSelectionViewModel(get(), get(), get(), get()) }
}
