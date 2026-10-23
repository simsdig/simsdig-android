package com.android.core.common.user.di

import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UpdateCurrentUserUseCase
import com.android.core.common.user.UploadImageUseCase
import com.android.core.common.user.UserRepository
import com.android.core.common.user.UserRepositoryImpl
import com.android.core.common.user.remote.UserApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val userModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(UserApiService::class.java) }
    single<UserRepository> { UserRepositoryImpl(apiService = get(), authPreferences = get()) }
    factory { GetCurrentUserUseCase(get()) }
    factory { UpdateCurrentUserUseCase(get()) }
    factory { UploadImageUseCase(get()) }
}
