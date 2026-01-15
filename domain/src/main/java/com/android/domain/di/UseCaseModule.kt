package com.android.domain.di

import com.android.domain.usecase.auth.GetSessionUseCase
import com.android.domain.usecase.auth.SignOutUseCase
import com.android.domain.usecase.user.GetCurrentUserUseCase
import com.android.domain.usecase.user.UpdateCurrentUserUseCase
import com.android.domain.usecase.user.UploadImageUseCase
import org.koin.dsl.module

val useCaseModule = module {

    factory { GetSessionUseCase(get()) }
    factory { SignOutUseCase(get(), get()) }
    factory { GetCurrentUserUseCase(get()) }
    factory { UpdateCurrentUserUseCase(get()) }
    factory { UploadImageUseCase(get()) }
}