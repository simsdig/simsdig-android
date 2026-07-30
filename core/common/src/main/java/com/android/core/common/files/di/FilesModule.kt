package com.android.core.common.files.di

import com.android.core.common.files.AssetUrlResolver
import com.android.core.common.files.AssetUrlResolverImpl
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.common.files.remote.PrivateFileApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Shared private-file wiring. Reuses the redirect-less Retrofit built by :core:network via the
 * runtime qualifier `named("privateFileRetrofit")` — the default `named("retrofit")` follows the
 * `307`, which is exactly what this resolver must not do.
 */
val filesModule = module {
    single {
        get<Retrofit>(qualifier = named("privateFileRetrofit")).create(PrivateFileApiService::class.java)
    }
    single<AssetUrlResolver> { AssetUrlResolverImpl(get()) }
    factory { ResolveAssetUrlUseCase(get()) }
}
