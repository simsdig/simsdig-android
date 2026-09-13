package com.android.feature.auth.di

import com.android.feature.auth.ui.school.SchoolSelectionViewModel
import com.android.feature.auth.ui.splash.SplashViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

/**
 * Auth feature DI. Only the two auth ViewModels live here — their dependencies resolve from the
 * already-registered shared kernel modules: `sessionModule` and `userModule` in :core:common for
 * the session and the profile, `schoolsModule` for the school list the picker reads, and
 * `oauthModule` for the browser sign-in itself. No auth-only repository or use case exists outside
 * that kernel.
 *
 * The Credential Manager clients that used to be built here are gone with the native Google
 * sign-in (SG-4): Google, Apple, passkeys and passwords are all offered by the school's own login
 * page inside the browser tab, so the app carries no provider SDK of its own.
 */
val authModule = module {
    // The trailing PushTokenLifecycle on each is bound by :core:notification's `notificationModule`
    // (AND-97): every path that confirms a live session registers this device's FCM token.
    viewModel { SplashViewModel(get(), get(), get()) }
    viewModel { SchoolSelectionViewModel(get(), get(), get(), get(), get(), get(), get()) }
}
