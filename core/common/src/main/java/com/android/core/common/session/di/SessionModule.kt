package com.android.core.common.session.di

import com.android.core.common.session.ChangePasswordRepository
import com.android.core.common.session.ChangePasswordRepositoryImpl
import com.android.core.common.session.ChangePasswordUseCase
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SessionRepositoryImpl
import com.android.core.common.session.SignOutUseCase
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.session.remote.ChangePasswordApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Shared session wiring.
 *
 * [SessionRepositoryImpl] reads the credential from the OAuth token store (`oauthModule`), the rest
 * of what it knows from [com.android.core.common.session.AuthPreferences] (`dataStoreModule`), and
 * takes the default unqualified [okhttp3.OkHttpClient] (:core:network's `networkModule`) only to
 * evict its connection pool at sign-out.
 *
 * What used to be here and is not any more (SG-4): the Better Auth `AuthApiService` with
 * `get-session` and `sign-out`, and the native Google sign-in exchange. Both are endpoints under
 * `/api/auth/` that answer 401 to an OAuth access token by design — the session comes from the
 * browser now, and the identity behind it from `GET api/users/me`.
 */
val sessionModule = module {
    single<SessionRepository> {
        SessionRepositoryImpl(authPreferences = get(), tokenStore = get(), okHttpClient = get())
    }

    // The UserRepository comes from `userModule`, also in :core:common.
    factory { SyncSessionUseCase(get(), get()) }

    // The PushTokenLifecycle comes from :core:notification's `notificationModule`, which is the only
    // module that binds it — resolved at runtime, like the Retrofit below. The cleanups are every
    // SignOutCleanup a feature module binds (attendance's offline copies, SG-199); none is an error.
    factory { SignOutUseCase(get(), get(), get(), getAll()) }

    // Self-service change password, on Core's own route (SG-11) and therefore on the ordinary
    // authenticated client — see ChangePasswordApiService.
    single { get<Retrofit>(qualifier = named("retrofit")).create(ChangePasswordApiService::class.java) }
    single<ChangePasswordRepository> { ChangePasswordRepositoryImpl(get()) }
    factory { ChangePasswordUseCase(get()) }
}
