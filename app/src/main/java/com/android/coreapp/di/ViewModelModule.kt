package com.android.coreapp.di

import com.android.coreapp.ui.navigation.PushRouteResolver
import com.android.coreapp.ui.screen.home.HomeViewModel
import com.android.coreapp.theme.ThemeViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel {
        HomeViewModel(get(), get(), get(), get(), get(), get(), get(), get())
    }

    // Notification tap → route (AND-97). Not a ViewModel, but it belongs to :app's navigation for
    // the same reason [PushRouteResolver] does: only this module sees every feature's routes.
    single { PushRouteResolver(getMyExams = get()) }

    viewModel {
        ThemeViewModel(get(), get())
    }

}
