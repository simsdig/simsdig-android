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

/**
 * The OAuth2 sign-in the app is built on (SG-4).
 *
 * The Retrofit is `named("oauthRetrofit")`, whose client carries no session and no cookie: these
 * are the calls that create a session, and the school being signed into must never be handed the
 * credential of the one before it. See :core:network's NetworkModule.
 *
 * Everything here is a `single`. The token store holds an in-memory copy of the pair, and the
 * coordinator holds the lock that keeps a hundred queued requests to one refresh — a second
 * instance of either would quietly undo both.
 */
val oauthModule = module {
    single { get<Retrofit>(qualifier = named("oauthRetrofit")).create(OAuthApiService::class.java) }

    single<OAuthRepository> { OAuthRepositoryImpl(get()) }

    // The Activity writes to the object; whoever waits for the browser reads this.
    single<OAuthCallbackSource> { OAuthCallbackEvent }

    single<TokenStore> { CachedTokenStore(EncryptedTokenStore(androidContext())) }

    single<PendingAuthorizationStore> { DataStorePendingAuthorizationStore(get()) }

    single {
        val repository = get<OAuthRepository>()
        val preferences = get<AuthPreferences>()

        TokenRefreshCoordinator(get()) { refreshToken ->
            // The school is read at the moment of the refresh rather than captured: this runs from
            // an OkHttp thread long after sign-in, and it has to name the school the stored tokens
            // actually belong to.
            val baseUrl = preferences.getBaseUrl()

            if (baseUrl.isNullOrBlank()) {
                // Nothing to refresh against. Not a refusal — the tokens are kept, and a relaunch
                // reads the school back from disk.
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
