package com.android.core.common.settings.di

import com.android.core.common.settings.GetSchoolSettingsUseCase
import com.android.core.common.settings.GetThemeModeUseCase
import com.android.core.common.settings.SetThemeModeUseCase
import com.android.core.common.settings.SettingsRepository
import com.android.core.common.settings.SettingsRepositoryImpl
import com.android.core.common.settings.ThemeRepository
import com.android.core.common.settings.ThemeRepositoryImpl
import com.android.core.common.settings.remote.SettingsApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val settingsModule = module {
    single<ThemeRepository> { ThemeRepositoryImpl(get()) }
    factory { GetThemeModeUseCase(get()) }
    factory { SetThemeModeUseCase(get()) }

    single { get<Retrofit>(qualifier = named("retrofit")).create(SettingsApiService::class.java) }
    single<SettingsRepository> { SettingsRepositoryImpl(get()) }
    factory { GetSchoolSettingsUseCase(get()) }
}
