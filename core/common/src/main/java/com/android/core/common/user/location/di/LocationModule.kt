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

/**
 * Wilayah (provinsi → kabupaten → kecamatan → desa) + negara. Lifted out of `:feature:profile` so
 * the admin editor can reach it without a feature-to-feature dependency. Like the rest of the
 * shared kernel, the api service reuses the Retrofit built by :core:network via the runtime
 * qualifier `named("retrofit")`.
 *
 * The repository is a `single` on purpose — it memoises each level, and a factory would throw that
 * cache away on every picker.
 */
val locationModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(LocationApiService::class.java) }
    single<LocationRepository> { LocationRepositoryImpl(apiService = get()) }

    factory { GetProvincesUseCase(get()) }
    factory { GetRegenciesUseCase(get()) }
    factory { GetDistrictsUseCase(get()) }
    factory { GetVillagesUseCase(get()) }
    factory { GetCountriesUseCase(get()) }
}
