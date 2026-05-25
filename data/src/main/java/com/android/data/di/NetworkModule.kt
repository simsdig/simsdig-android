package com.android.data.di

import com.android.data.BuildConfig
import com.android.data.source.remote.dto.deserializer.ResultDeserializer
import com.android.data.source.remote.dto.response.Result
import com.android.data.source.remote.serializer.PatchableTypeAdapterFactory
import com.android.data.source.remote.retrofit.AnnouncementApiService
import com.android.data.source.remote.retrofit.AttendanceApiService
import com.android.data.source.remote.retrofit.AuthApiService
import com.android.data.source.remote.retrofit.LetterApiService
import com.android.data.source.remote.retrofit.LocationApiService
import com.android.data.source.remote.retrofit.SettingsApiService
import com.android.data.source.remote.retrofit.UserApiService
import com.android.data.utils.AuthInterceptor
import com.android.data.utils.DynamicBaseUrlInterceptor
import com.android.data.utils.TokenAuthenticator
import com.android.data.utils.WebViewCookieJar
import com.android.domain.common.Constant
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

val networkModule = module {

    single<Gson> {
        GsonBuilder()
            .registerTypeAdapter(Result::class.java, ResultDeserializer())
            .registerTypeAdapterFactory(PatchableTypeAdapterFactory())
            .create()
    }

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

    single(named("wpOkHttpClient")) {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    single { AuthInterceptor(authPreferences = get()) }

    single { TokenAuthenticator(get()) }

    single(named("wpRetrofit")) {
        Retrofit.Builder()
            .baseUrl(Constant.BASE_URL_WP)
            .client(get(named("wpOkHttpClient")))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    single(named("retrofit")) {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(get())
            .addConverterFactory(GsonConverterFactory.create(get()))
            .build()
    }

    single {
        get<Retrofit>(qualifier = named("retrofit"))
            .create(AuthApiService::class.java)
    }

    single {
        get<Retrofit>(qualifier = named("retrofit"))
            .create(UserApiService::class.java)
    }

    single {
        get<Retrofit>(qualifier = named("retrofit"))
            .create(LetterApiService::class.java)
    }

    single {
        get<Retrofit>(qualifier = named("wpRetrofit"))
            .create(AnnouncementApiService::class.java)
    }

    single {
        get<Retrofit>(qualifier = named("retrofit"))
            .create(AttendanceApiService::class.java)
    }

    single {
        get<Retrofit>(qualifier = named("retrofit"))
            .create(SettingsApiService::class.java)
    }

    single {
        get<Retrofit>(qualifier = named("retrofit"))
            .create(LocationApiService::class.java)
    }
}
