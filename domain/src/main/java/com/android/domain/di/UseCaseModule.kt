package com.android.domain.di

import com.android.domain.usecase.GetSessionUseCase
import com.android.domain.usecase.SignOutUseCase
import org.koin.dsl.module

val useCaseModule = module {

    factory { GetSessionUseCase(get()) }
    factory { SignOutUseCase(get()) }
}