package com.android.core.common.schools.di

import com.android.core.common.schools.GetSchoolsUseCase
import com.android.core.common.schools.SchoolDirectoryRepository
import com.android.core.common.schools.SchoolDirectoryRepositoryImpl
import com.android.core.common.schools.remote.SchoolDirectoryApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * The school list the picker reads (SG-4).
 *
 * The Retrofit here is `named("schoolDirectoryRetrofit")`, not the shared `named("retrofit")`: this
 * is the only call in the app that goes to the central host instead of to the school the session
 * belongs to, so it carries no session and is not host-rewritten. See :core:network's NetworkModule.
 */
val schoolsModule = module {
    single { get<Retrofit>(qualifier = named("schoolDirectoryRetrofit")).create(SchoolDirectoryApiService::class.java) }
    single<SchoolDirectoryRepository> { SchoolDirectoryRepositoryImpl(get()) }
    factory { GetSchoolsUseCase(get()) }
}
