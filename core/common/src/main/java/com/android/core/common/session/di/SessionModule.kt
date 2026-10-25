package com.android.core.common.session.di

import com.android.core.common.session.ChangePasswordRepository
import com.android.core.common.session.ChangePasswordRepositoryImpl
import com.android.core.common.session.ChangePasswordUseCase
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SessionRepositoryImpl
import com.android.core.common.session.SignOutUseCase
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.session.remote.ChangePasswordApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val sessionModule = module {
    single<SessionRepository> {
        SessionRepositoryImpl(authPreferences = get(), tokenStore = get(), okHttpClient = get())
    }

    factory { SyncSessionUseCase(get(), get()) }

    // [PushTokenLifecycle] is bound only by :core:notification and resolved at runtime; the cleanups are every SignOutCleanup a feature binds.
    factory { SignOutUseCase(get(), get(), get(), getAll()) }

    single { get<Retrofit>(qualifier = named("retrofit")).create(ChangePasswordApiService::class.java) }
    single<ChangePasswordRepository> { ChangePasswordRepositoryImpl(get()) }
    factory { ChangePasswordUseCase(get()) }
}
