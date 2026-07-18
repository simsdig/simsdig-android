package com.android.core.network.di

import com.android.core.network.AuthInterceptor
import com.android.core.network.BuildConfig
import com.android.core.network.DynamicBaseUrlInterceptor
import com.android.core.network.ResultDeserializer
import com.android.core.network.TokenAuthenticator
import com.android.core.network.WebViewCookieJar
import com.android.core.common.user.remote.dto.response.Result
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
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
            .addInterceptor(DynamicBaseUrlInterceptor())
            .addInterceptor(get<AuthInterceptor>())
            .addInterceptor(loggingInterceptor)
            .authenticator(get<TokenAuthenticator>())
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    // OkHttpClient for S3 uploads (strips auth headers)
    single(named("uploadOkHttpClient")) {
        OkHttpClient.Builder()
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

    single { AuthInterceptor(authPreferences = get()) }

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
}
