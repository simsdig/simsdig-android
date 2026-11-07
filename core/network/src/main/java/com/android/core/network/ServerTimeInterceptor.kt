package com.android.core.network

import com.android.core.common.time.ServerClock
import okhttp3.Interceptor
import okhttp3.Response

class ServerTimeInterceptor(private val serverClock: ServerClock) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        response.headers.getDate("Date")?.let { serverClock.onServerTime(it.time) }
        return response
    }
}
