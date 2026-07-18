package com.android.core.common.upload.di

import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.UploadRepository
import com.android.core.common.upload.UploadRepositoryImpl
import com.android.core.common.upload.remote.PresignedApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Shared upload/presigned wiring. Reuses the Retrofit built by :core:network via the runtime
 * qualifier `named("retrofit")`.
 */
val uploadModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(PresignedApiService::class.java) }
    single<UploadRepository> { UploadRepositoryImpl(get()) }
    factory { CreatePresignedUrlUseCase(get()) }
}
