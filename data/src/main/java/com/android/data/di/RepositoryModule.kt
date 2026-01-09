package com.android.data.di

import com.android.data.repository.AuthRepositoryImpl
import com.android.domain.repository.AuthRepository
import org.koin.dsl.module

val repositoryModule = module {
    single<AuthRepository>{
        AuthRepositoryImpl(authApiService = get())
    }
}