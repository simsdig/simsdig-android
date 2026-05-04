package com.android.data.di

import com.android.data.repository.AnnouncementRepositoryImpl
import com.android.data.repository.AttendanceRepositoryImpl
import com.android.data.repository.AuthRepositoryImpl
import com.android.data.repository.LetterRepositoryImpl
import com.android.data.repository.LocationRepositoryImpl
import com.android.data.repository.SessionRepositoryImpl
import com.android.data.repository.SettingsRepositoryImpl
import com.android.data.repository.UserRepositoryImpl
import com.android.domain.repository.AnnouncementRepository
import com.android.domain.repository.AttendanceRepository
import com.android.domain.repository.AuthRepository
import com.android.domain.repository.LetterRepository
import com.android.domain.repository.LocationRepository
import com.android.domain.repository.SessionRepository
import com.android.domain.repository.SettingsRepository
import com.android.domain.repository.UserRepository
import org.koin.dsl.module

val repositoryModule = module {
    single<AuthRepository>{
        AuthRepositoryImpl(authApiService = get())
    }

    single<SessionRepository> {
        SessionRepositoryImpl(
            authPreferences = get(),
            okHttpClient = get()
        )
    }

    single<UserRepository>{
        UserRepositoryImpl(
            apiService = get(),
            authPreferences = get()
        )
    }

    single<LetterRepository>{
        LetterRepositoryImpl(apiService = get())
    }

    single<AnnouncementRepository> {
        AnnouncementRepositoryImpl(apiService = get())
    }

    single<AttendanceRepository> {
        AttendanceRepositoryImpl(apiService = get())
    }

    single<SettingsRepository> {
        SettingsRepositoryImpl(apiService = get())
    }

    single<LocationRepository> {
        LocationRepositoryImpl(apiService = get())
    }
}