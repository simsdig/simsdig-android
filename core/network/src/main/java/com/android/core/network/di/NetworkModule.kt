package com.android.core.network.di

import com.android.core.network.ApiErrorInterceptor
import com.android.core.network.AuthInterceptor
import com.android.core.network.BuildConfig
import com.android.core.network.DynamicBaseUrlInterceptor
import com.android.core.network.ResultDeserializer
import com.android.core.network.TokenAuthenticator
import com.android.core.network.UserAgentInterceptor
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

        // No CookieJar since SG-4. The credential is the OAuth bearer AuthInterceptor attaches;
        // the WebView cookie it used to carry alongside belonged to a login screen that no longer
        // exists, and sending both is what the backend's origin check kept refusing.
        OkHttpClient.Builder()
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

    // Client for the authenticated private-file route (GET api/files/<key>), which serves letters,
    // assignment submissions, alumni diplomas and staged temp/ uploads — objects written with a
    // private ACL whose CDN URL answers 403.
    //
    // Deliberately does NOT follow the 307: the whole point of the call is the presigned URL in
    // `Location`, which carries its own SigV4 signature and is rejected by the storage host if a
    // request also presents an Authorization header. Not following it also means the session never
    // leaves this school's host. It no longer adds an Origin header: that was there for the session
    // cookie this client used to send, and the origin check the backend answered with 403 only ever
    // applied to a cookie-bearing request.
    single(named("privateFileOkHttpClient")) {
        get<OkHttpClient>().newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    single(named("privateFileRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get(named("privateFileOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    // Client for the central host that lists the schools (SG-4), the one address in the app that is
    // not a school server. It carries the app's User-Agent and nothing else: no
    // DynamicBaseUrlInterceptor, because this host is fixed and must not be rewritten to whichever
    // school is selected; no AuthInterceptor and no CookieJar, because the list is read before
    // anyone has signed in and a school's session must never travel to a third host; no
    // ApiErrorInterceptor and no TokenAuthenticator, because the error codes and the 401 those two
    // act on are Core's, and a failure here is a list that could not be loaded, not a dead session.
    single(named("schoolDirectoryOkHttpClient")) {
        schoolDirectoryOkHttpClient(userAgent = get())
    }

    // Bound to the central host itself rather than to BuildConfig.BASE_URL: this is the one Retrofit
    // whose baseUrl is the address that is actually called.
    single(named("schoolDirectoryRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.SCHOOL_DIRECTORY_URL)
            .client(get(named("schoolDirectoryOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    // Client for a school's own OAuth2 endpoints (SG-4): discovery, the code exchange, the token
    // refresh and the revocation a sign-out sends. It carries the app's User-Agent — which is what
    // names the device in the account security menu, because the server reads the session row's
    // device name off it — and nothing else. No AuthInterceptor and no CookieJar: these are the
    // calls that CREATE the session, so handing them the previous one would send one school's
    // credential to another. No TokenAuthenticator either, or a refused refresh would answer its
    // own 401 by refreshing again.
    single(named("oauthOkHttpClient")) {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            // BASIC rather than BODY, unlike every other client here: the body of a token response
            // is a refresh token good for 30 days, and a debug build must not write one into
            // logcat.
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        OkHttpClient.Builder()
            .addInterceptor(get<UserAgentInterceptor>())
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    // The base URL is a formality: every call on OAuthApiService carries a full @Url, taken from
    // the school's own discovery document. Retrofit still requires one to be set.
    single(named("oauthRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get(named("oauthOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    single { AuthInterceptor(session = get()) }

    // Added to every client built above (privateFileOkHttpClient inherits it from the default one),
    // so no request leaves the device introducing itself as okhttp. The app token is built in
    // :core:common — the login WebView appends the same one to the browser's UA, which is what makes
    // a WebView login and a native login attributable to one client in login history.
    single { UserAgentInterceptor(userAgent = AppUserAgent.forOkHttp(androidContext())) }

    // Shared by every client below: it restores the school host from disk when SchoolProvider is
    // empty (process death), so one restore serves all of them.
    single { DynamicBaseUrlInterceptor(authPreferences = get()) }

    single { ApiErrorInterceptor(authPreferences = get(), tokenStore = get()) }

    single { TokenAuthenticator(get(), get()) }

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
}

/**
 * Connect budget of [schoolDirectoryOkHttpClient] for each address of the central host (SG-223).
 *
 * The central host is behind Cloudflare, which answers its name with two IPv4 and two IPv6
 * addresses. OkHttp 4 tries a host's addresses one after the other in the order DNS gave them, and
 * gives each the whole connect timeout, so a network that could not reach the first one kept the
 * picker on its spinner for the full 30 seconds before the next address was tried. A connect to
 * Cloudflare takes about 100 ms, and 5 seconds still leaves a slow mobile network three SYNs, so
 * this is what each unreachable address costs now: 5 seconds for one, 10 for a broken IPv6 path
 * that puts both AAAA addresses first.
 *
 * The price is a TCP handshake slower than 5 seconds, on a very poor 2G signal, which now fails
 * every address and shows the picker's connection error with its retry, where 30 seconds might
 * still have got through.
 */
private const val SCHOOL_DIRECTORY_CONNECT_TIMEOUT_SECONDS = 5L

/**
 * The client for the central host that lists the schools (SG-4). Built here rather than inside the
 * module so a test can try the same client against an address that never answers.
 */
internal fun schoolDirectoryOkHttpClient(userAgent: UserAgentInterceptor): OkHttpClient {
    val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BODY
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    return OkHttpClient.Builder()
        .addInterceptor(userAgent)
        .addInterceptor(loggingInterceptor)
        .connectTimeout(SCHOOL_DIRECTORY_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
}
