package com.android.domain.di

import com.android.domain.usecase.auth.GetSessionUseCase
import com.android.domain.usecase.auth.SignOutUseCase
import com.android.domain.usecase.user.GetCurrentUserUseCase
import org.koin.dsl.module

val useCaseModule = module {

    factory { GetSessionUseCase(get()) }
    factory { SignOutUseCase(get()) }
    factory { GetCurrentUserUseCase(get()) }
}