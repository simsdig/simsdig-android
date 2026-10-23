package com.android.core.common.user.location.di

import com.android.core.common.user.location.GetCountriesUseCase
import com.android.core.common.user.location.GetDistrictsUseCase
import com.android.core.common.user.location.GetProvincesUseCase
import com.android.core.common.user.location.GetRegenciesUseCase
import com.android.core.common.user.location.GetVillagesUseCase
import com.android.core.common.user.location.LocationApiService
import com.android.core.common.user.location.LocationRepository
import com.android.core.common.user.location.LocationRepositoryImpl
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val locationModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(LocationApiService::class.java) }
    single<LocationRepository> { LocationRepositoryImpl(apiService = get()) }

    factory { GetProvincesUseCase(get()) }
    factory { GetRegenciesUseCase(get()) }
    factory { GetDistrictsUseCase(get()) }
    factory { GetVillagesUseCase(get()) }
    factory { GetCountriesUseCase(get()) }
}
