package com.android.core.network.di

import com.android.core.network.ApiErrorInterceptor
import com.android.core.network.AuthInterceptor
import com.android.core.network.BuildConfig
import com.android.core.network.DynamicBaseUrlInterceptor
import com.android.core.network.OriginHeaderInterceptor
import com.android.core.network.ResultDeserializer
import com.android.core.network.TokenAuthenticator
import com.android.core.network.UserAgentInterceptor
import com.android.core.network.WebViewCookieJar
import com.android.core.common.AppUserAgent
import com.android.core.common.user.remote.dto.response.Result
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Shared network infrastructure consumed by every module.
 *
 * The shared [Gson] (with the response deserializers) is provided by this module and consumed by
 * the `named("retrofit")` Retrofit's converter factory.
 * Feature modules reuse the shared beans through runtime qualifiers instead of a compile
 * dependency: `get<Retrofit>(named("retrofit"))` for the authenticated client and
 * `get(named("uploadOkHttpClient"))` for the auth-stripped S3 upload client.
 *
 * Every client built here installs [UserAgentInterceptor] (AND-101), so no request is left on
 * OkHttp's default library product token.
 */
val networkModule = module {

    single {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        OkHttpClient.Builder()
            .cookieJar(WebViewCookieJar())
            .addInterceptor(get<UserAgentInterceptor>())
            .addInterceptor(get<DynamicBaseUrlInterceptor>())
            .addInterceptor(get<AuthInterceptor>())
            .addInterceptor(loggingInterceptor)
            .addInterceptor(get<ApiErrorInterceptor>())
            .authenticator(get<TokenAuthenticator>())
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    // OkHttpClient for S3 uploads (strips auth headers)
    //
    // Carries the app's User-Agent too. The presigned PUT is a SigV4 *query-string* signature minted
    // by Core (`client.file(key).presign(...)`) before the device ever speaks, so it cannot sign a
    // header whose value it does not know — and OkHttp has been sending its own `okhttp/4.x` on
    // these uploads all along without breaking the signature, which settles it: `User-Agent` is not
    // among the signed headers, and changing its value cannot invalidate the URL.
    single(named("uploadOkHttpClient")) {
        OkHttpClient.Builder()
            .addInterceptor(get<UserAgentInterceptor>())
            .addNetworkInterceptor { chain ->
                val original = chain.request()
                val request = original.newBuilder()
                    .removeHeader("Authorization")
                    .removeHeader("Cookie")
                    .method(original.method, original.body)
                    .build()
                chain.proceed(request)
            }
            .connectTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    // Cookieless OkHttp client for the native Google sign-in exchange (POST /api/auth/sign-in/social).
    // Better Auth's origin-check rejects the auth request with 403 MISSING_OR_NULL_ORIGIN when a
    // cookie is present (this exact bug hit the iOS app), so this client installs NO CookieJar
    // (defaults to CookieJar.NO_COOKIES) and additionally strips any Cookie header. It keeps
    // DynamicBaseUrlInterceptor (per-school host rewrite in production) and AuthInterceptor (adds the
    // Bearer for the follow-up get-session; a no-op during the tokenless sign-in call). No
    // TokenAuthenticator: a 401 here is a domain error (invalid ID token / Google account not linked)
    // handled by the repository, not a session expiry.
    single(named("authNoCookieOkHttpClient")) {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        OkHttpClient.Builder()
            .addInterceptor(get<UserAgentInterceptor>())
            .addInterceptor(get<DynamicBaseUrlInterceptor>())
            .addInterceptor(get<AuthInterceptor>())
            .addNetworkInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder().removeHeader("Cookie").build()
                )
            }
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    // Cookie-authenticated OkHttp client for authenticated Better Auth mutations (e.g. POST
    // /api/auth/change-password). Unlike authNoCookieOkHttpClient, this KEEPS the session cookie
    // (via WebViewCookieJar) — the credential that actually authenticates every request in the app —
    // and instead satisfies Better Auth's origin-check by adding an Origin header (OriginHeaderInterceptor)
    // so the cookie-bearing request is not rejected with 403 MISSING_OR_NULL_ORIGIN. AuthInterceptor
    // still attaches the Bearer (harmless). No TokenAuthenticator: a 401 here is a domain error
    // (wrong current password), not a session expiry, so it must not trigger a token refresh.
    single(named("authCookieOriginOkHttpClient")) {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        OkHttpClient.Builder()
            .cookieJar(WebViewCookieJar())
            .addInterceptor(get<UserAgentInterceptor>())
            .addInterceptor(get<DynamicBaseUrlInterceptor>())
            .addInterceptor(OriginHeaderInterceptor())
            .addInterceptor(get<AuthInterceptor>())
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    // Client for the authenticated private-file route (GET api/files/<key>), which serves letters,
    // assignment submissions, alumni diplomas and staged temp/ uploads — objects written with a
    // private ACL whose CDN URL answers 403.
    //
    // Deliberately does NOT follow the 307: the whole point of the call is the presigned URL in
    // `Location`, which carries its own SigV4 signature and is rejected by the storage host if a
    // request also presents an Authorization header. Not following it also means the session never
    // leaves this school's host. OriginHeaderInterceptor is added on top of the shared client's
    // interceptors (user-agent + host rewrite + Bearer + logging) because this request carries the
    // session cookie, and a cookie-bearing request with no Origin is what the backend answers with 403
    // MISSING_OR_NULL_ORIGIN — the same trap the iOS asset session sidesteps.
    single(named("privateFileOkHttpClient")) {
        get<OkHttpClient>().newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(OriginHeaderInterceptor())
            .build()
    }

    single(named("privateFileRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get(named("privateFileOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    single { AuthInterceptor(authPreferences = get()) }

    // Added to every client built above (privateFileOkHttpClient inherits it from the default one),
    // so no request leaves the device introducing itself as okhttp. The app token is built in
    // :core:common — the login WebView appends the same one to the browser's UA, which is what makes
    // a WebView login and a native login attributable to one client in login history.
    single { UserAgentInterceptor(userAgent = AppUserAgent.forOkHttp(androidContext())) }

    // Shared by every client below: it restores the school host from disk when SchoolProvider is
    // empty (process death), so one restore serves all of them.
    single { DynamicBaseUrlInterceptor(authPreferences = get()) }

    single { ApiErrorInterceptor(authPreferences = get()) }

    single { TokenAuthenticator(get()) }

    single<Gson> {
        GsonBuilder()
            .registerTypeAdapter(Result::class.java, ResultDeserializer())
            .registerTypeAdapterFactory(PatchableTypeAdapterFactory())
            .create()
    }

    single(named("retrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get())
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    // Retrofit bound to the cookieless client above, for the native Google sign-in exchange.
    // Same baseUrl as the default (localhost placeholder in production, rewritten at request time by
    // DynamicBaseUrlInterceptor to the school selected in SchoolProvider).
    single(named("authNoCookieRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get(named("authNoCookieOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    // Retrofit bound to the cookie + Origin client above, for authenticated Better Auth mutations
    // (change-password). Same baseUrl/host-rewrite semantics as the default client.
    single(named("authCookieOriginRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get(named("authCookieOriginOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }
}
