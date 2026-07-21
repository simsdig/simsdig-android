package com.android.coreapp.di

import com.android.coreapp.ui.screen.home.HomeViewModel
import com.android.coreapp.theme.ThemeViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel {
        HomeViewModel(get(), get(), get(), get(), get(), get(), get(), get())
    }

    viewModel {
        ThemeViewModel(get(), get())
    }

}
