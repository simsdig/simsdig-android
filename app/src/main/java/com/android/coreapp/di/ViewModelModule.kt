package com.android.coreapp.di

import com.android.coreapp.ui.screen.announcement.detail.AnnouncementDetailViewModel
import com.android.coreapp.ui.screen.announcement.list.AnnouncementListViewModel
import com.android.coreapp.ui.screen.attendance.AttendanceViewModel
import com.android.coreapp.ui.screen.attendance.history.AttendanceHistoryViewModel
import com.android.coreapp.ui.screen.home.HomeViewModel
import com.android.coreapp.ui.screen.letter.create.LetterCreateViewModel
import com.android.coreapp.ui.screen.letter.detail.LetterDetailViewModel
import com.android.coreapp.ui.screen.letter.list.LetterListViewModel
import com.android.coreapp.ui.screen.login.LoginViewModel
import com.android.coreapp.ui.screen.profile.edit.EditProfileViewModel
import com.android.coreapp.ui.screen.profile.main.ProfileViewModel
import com.android.coreapp.ui.screen.school.SchoolSelectionViewModel
import com.android.coreapp.ui.screen.splash.SplashViewModel
import com.android.coreapp.utils.LocationService
import com.android.domain.repository.SessionRepository
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val viewModelModule = module {
    single { LocationService(get()) }

    viewModel {
        SplashViewModel(get(), get())
    }
    viewModel {
        LoginViewModel(get(), get(), get())
    }
    viewModel {
        SchoolSelectionViewModel(get(), get())
    }
    viewModel {
        HomeViewModel(get(), get(), get(), get(), get(), get(), get())
    }
    viewModel {
        LetterCreateViewModel(get(), get(), get(), get(), get(), get(named("uploadOkHttpClient")))
    }
    viewModel {
        LetterListViewModel(get())
    }
    viewModel {
        LetterDetailViewModel(get())
    }
    viewModel {
        com.android.coreapp.ui.screen.letter.revise.LetterReviseViewModel(get(), get(), get(), get(), get(named("uploadOkHttpClient")))
    }

    viewModel {
        EditProfileViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get())
    }

    viewModel {
        ProfileViewModel(get(), get())
    }

    viewModel {
        AnnouncementListViewModel(get())
    }
    viewModel {
        AnnouncementDetailViewModel(get())
    }

    viewModel<AttendanceViewModel> {
        AttendanceViewModel(get(), get(), get(), get(), get(), get(), get(named("uploadOkHttpClient")), get<SessionRepository>())
    }

    viewModel {
        AttendanceHistoryViewModel(get())
    }

}
