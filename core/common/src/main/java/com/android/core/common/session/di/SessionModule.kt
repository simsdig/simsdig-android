package com.android.core.common.session.di

import com.android.core.common.session.AuthRepository
import com.android.core.common.session.AuthRepositoryImpl
import com.android.core.common.session.ChangePasswordRepository
import com.android.core.common.session.ChangePasswordRepositoryImpl
import com.android.core.common.session.ChangePasswordUseCase
import com.android.core.common.session.GetSessionUseCase
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SessionRepositoryImpl
import com.android.core.common.session.SignInWithGoogleUseCase
import com.android.core.common.session.SignOutUseCase
import com.android.core.common.session.SocialAuthRepository
import com.android.core.common.session.SocialAuthRepositoryImpl
import com.android.core.common.session.remote.AuthApiService
import com.android.core.common.session.remote.ChangePasswordApiService
import com.android.core.common.session.remote.SocialAuthApiService
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Shared session + auth-lifecycle wiring. The [AuthApiService] reuses the Retrofit built by
 * :core:network via the runtime qualifier `named("retrofit")` — no compile dependency on
 * :core:network is required. [SessionRepositoryImpl] depends on
 * [com.android.core.common.session.AuthPreferences] (provided by `dataStoreModule`) and the
 * default unqualified [okhttp3.OkHttpClient] (provided by :core:network's `networkModule`).
 */
val sessionModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(AuthApiService::class.java) }
    single<SessionRepository> { SessionRepositoryImpl(authPreferences = get(), okHttpClient = get()) }
    single<AuthRepository> { AuthRepositoryImpl(get()) }
    factory { GetSessionUseCase(get()) }
    // The PushTokenLifecycle comes from :core:notification's `notificationModule`, which is the only
    // module that binds it — resolved at runtime, like the Retrofit above.
    factory { SignOutUseCase(get(), get(), get()) }

    // Native Google sign-in — cookieless exchange (see NetworkModule's authNoCookieRetrofit).
    single { get<Retrofit>(qualifier = named("authNoCookieRetrofit")).create(SocialAuthApiService::class.java) }
    single<SocialAuthRepository> { SocialAuthRepositoryImpl(get()) }
    factory { SignInWithGoogleUseCase(get()) }

    // Self-service change password — cookie + Origin client. Sends the valid session cookie and an
    // Origin header so Better Auth's /api/auth/* origin-check passes (bearer-only was rejected 401).
    single { get<Retrofit>(qualifier = named("authCookieOriginRetrofit")).create(ChangePasswordApiService::class.java) }
    single<ChangePasswordRepository> { ChangePasswordRepositoryImpl(get()) }
    factory { ChangePasswordUseCase(get()) }
}
