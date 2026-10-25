package com.android.feature.auth.di

import com.android.feature.auth.ui.school.SchoolSelectionViewModel
import com.android.feature.auth.ui.splash.SplashViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val authModule = module {
    // PushTokenLifecycle is bound by :core:notification (AND-97): every confirmed session registers the FCM token.
    viewModel { SplashViewModel(get(), get(), get()) }
    viewModel { SchoolSelectionViewModel(get(), get(), get(), get(), get(), get(), get()) }
}
