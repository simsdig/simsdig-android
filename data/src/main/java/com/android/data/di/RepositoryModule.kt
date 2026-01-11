package com.android.data.di

import com.android.data.repository.AuthRepositoryImpl
import com.android.data.repository.UserRepositoryImpl
import com.android.domain.repository.AuthRepository
import com.android.domain.repository.UserRepository
import org.koin.dsl.module

val repositoryModule = module {
    single<AuthRepository>{
        AuthRepositoryImpl(authApiService = get())
    }

    single<UserRepository>{
        UserRepositoryImpl(apiService = get())
    }
}