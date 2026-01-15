package com.android.coreapp.di

import com.android.coreapp.ui.screen.home.HomeViewModel
import com.android.coreapp.ui.screen.login.LoginViewModel
import com.android.coreapp.ui.screen.profile.EditProfileViewModel
import com.android.coreapp.ui.screen.profile.ProfileViewModel
import com.android.coreapp.ui.screen.splash.SplashViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel { SplashViewModel(get(), get()) }
    viewModel { LoginViewModel(get(), get()) }
    viewModel { HomeViewModel(get(), get(), get()) }
    viewModel { ProfileViewModel(get()) }
    viewModel { EditProfileViewModel(get(), get(), get(), get()) }
}
