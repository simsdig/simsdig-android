package com.android.core.common.files.di

import com.android.core.common.files.AssetUrlResolver
import com.android.core.common.files.AssetUrlResolverImpl
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.common.files.remote.PrivateFileApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/** Uses the redirect-less `named("privateFileRetrofit")`: the default client follows the 307, which this resolver must not do. */
val filesModule = module {
    single {
        get<Retrofit>(qualifier = named("privateFileRetrofit")).create(PrivateFileApiService::class.java)
    }
    single<AssetUrlResolver> { AssetUrlResolverImpl(get()) }
    factory { ResolveAssetUrlUseCase(get()) }
}
