package com.android.core.common.schools.di

import com.android.core.common.schools.GetSchoolsUseCase
import com.android.core.common.schools.SchoolDirectoryRepository
import com.android.core.common.schools.SchoolDirectoryRepositoryImpl
import com.android.core.common.schools.remote.SchoolDirectoryApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/** Uses `named("schoolDirectoryRetrofit")`: the central host, with no session and no host rewrite. */
val schoolsModule = module {
    single { get<Retrofit>(qualifier = named("schoolDirectoryRetrofit")).create(SchoolDirectoryApiService::class.java) }
    single<SchoolDirectoryRepository> { SchoolDirectoryRepositoryImpl(get()) }
    factory { GetSchoolsUseCase(get()) }
}
