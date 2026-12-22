package com.android.coreapp.di

import com.android.coreapp.ui.navigation.PushRouteResolver
import com.android.coreapp.ui.screen.home.HomeViewModel
import com.android.coreapp.ui.screen.notification.NotificationViewModel
import com.android.coreapp.theme.ThemeViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel {
        HomeViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get())
    }

    single { PushRouteResolver(getMyExams = get()) }

    viewModel {
        NotificationViewModel(
            getNotifications = get(),
            markRead = get(),
            markAllRead = get(),
            deleteNotification = get(),
            clearNotifications = get()
        )
    }

    viewModel {
        ThemeViewModel(get(), get())
    }

}
