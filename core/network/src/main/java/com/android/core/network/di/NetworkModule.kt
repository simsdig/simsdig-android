package com.android.core.network.di

import com.android.core.network.ApiErrorInterceptor
import com.android.core.network.AuthInterceptor
import com.android.core.network.BuildConfig
import com.android.core.network.DynamicBaseUrlInterceptor
import com.android.core.network.ResultDeserializer
import com.android.core.network.ServerTimeInterceptor
import com.android.core.network.TokenAuthenticator
import com.android.core.network.UserAgentInterceptor
import com.android.core.common.AppUserAgent
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.time.ServerClock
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

/** Shared network infrastructure. Feature modules reuse it through runtime qualifiers, e.g. `get<Retrofit>(named("retrofit"))`. */
val networkModule = module {

    single {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        // No CookieJar: the credential is the OAuth bearer, and sending a cookie alongside it is what the backend's origin check refused.
        OkHttpClient.Builder()
            .addInterceptor(get<UserAgentInterceptor>())
            .addInterceptor(get<DynamicBaseUrlInterceptor>())
            .addInterceptor(get<AuthInterceptor>())
            .addInterceptor(loggingInterceptor)
            .addInterceptor(get<ApiErrorInterceptor>())
            .addInterceptor(get<ServerTimeInterceptor>())
            .authenticator(get<TokenAuthenticator>())
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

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

    // Authenticated private-file route (GET api/files/<key>). Deliberately does NOT follow the 307: the presigned URL in
    // `Location` is rejected by the storage host if a request also carries an Authorization header.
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

    // Central school-list host (SG-4): fixed host, so no DynamicBaseUrlInterceptor; read before sign-in, so no AuthInterceptor;
    // its failures are not a dead session, so no ApiErrorInterceptor or TokenAuthenticator.
    single(named("schoolDirectoryOkHttpClient")) {
        schoolDirectoryOkHttpClient(userAgent = get())
    }

    single(named("schoolDirectoryRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.SCHOOL_DIRECTORY_URL)
            .client(get(named("schoolDirectoryOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    // A school's OAuth2 endpoints (SG-4). These calls CREATE the session, so no AuthInterceptor (it would send the previous
    // school's credential), and no TokenAuthenticator (a refused refresh would refresh again).
    single(named("oauthOkHttpClient")) {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            // BASIC, not BODY: a token response carries a 30-day refresh token that must not reach logcat.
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

    single(named("oauthRetrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get(named("oauthOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create(get<Gson>()))
            .build()
    }

    single { AuthInterceptor(session = get()) }

    single { UserAgentInterceptor(userAgent = AppUserAgent.forOkHttp(androidContext())) }

    single { DynamicBaseUrlInterceptor(authPreferences = get()) }

    single { ApiErrorInterceptor(authPreferences = get(), tokenStore = get()) }

    single { TokenAuthenticator(get(), get()) }

    single { ServerClock() }

    single { SchoolTimeZone() }

    single { ServerTimeInterceptor(serverClock = get()) }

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
 * Connect budget per address of the central host (SG-223). OkHttp 4 gives each address the full connect timeout,
 * so an unreachable first address would keep the picker on its spinner for 30 seconds.
 */
private const val SCHOOL_DIRECTORY_CONNECT_TIMEOUT_SECONDS = 5L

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
