package com.android.core.common.oauth.di

import com.android.core.common.oauth.CachedTokenStore
import com.android.core.common.oauth.CompleteSignInUseCase
import com.android.core.common.oauth.DataStorePendingAuthorizationStore
import com.android.core.common.oauth.EncryptedTokenStore
import com.android.core.common.oauth.OAuthCallbackEvent
import com.android.core.common.oauth.OAuthCallbackSource
import com.android.core.common.oauth.OAuthRepository
import com.android.core.common.oauth.OAuthRepositoryImpl
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.oauth.PendingAuthorizationStore
import com.android.core.common.oauth.RefreshOutcome
import com.android.core.common.oauth.StartSignInUseCase
import com.android.core.common.oauth.TokenRefreshCoordinator
import com.android.core.common.oauth.TokenStore
import com.android.core.common.oauth.remote.OAuthApiService
import com.android.core.common.session.AuthPreferences
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/** Everything here is a `single`: the token store holds an in-memory copy and the coordinator holds the refresh lock; a second instance undoes both. */
val oauthModule = module {
    single { get<Retrofit>(qualifier = named("oauthRetrofit")).create(OAuthApiService::class.java) }

    single<OAuthRepository> { OAuthRepositoryImpl(get()) }

    single<OAuthCallbackSource> { OAuthCallbackEvent }

    single<TokenStore> { CachedTokenStore(EncryptedTokenStore(androidContext())) }

    single<PendingAuthorizationStore> { DataStorePendingAuthorizationStore(get()) }

    single {
        val repository = get<OAuthRepository>()
        val preferences = get<AuthPreferences>()

        TokenRefreshCoordinator(get()) { refreshToken ->
            // Read the school at refresh time, not at construction: this runs on an OkHttp thread long after sign-in.
            val baseUrl = preferences.getBaseUrl()

            if (baseUrl.isNullOrBlank()) {
                RefreshOutcome.Failed(IllegalStateException("no school stored to refresh against"))
            } else {
                repository.refresh(baseUrl, refreshToken)
            }
        }
    }

    single {
        val preferences = get<AuthPreferences>()

        OAuthSessionManager(
            tokenStore = get(),
            refreshCoordinator = get(),
            repository = get(),
            currentBaseUrl = { preferences.getBaseUrl() },
            saveBaseUrl = { preferences.saveBaseUrl(it) },
        )
    }

    factory { StartSignInUseCase(get(), get()) }
    factory { CompleteSignInUseCase(get(), get()) }
}
