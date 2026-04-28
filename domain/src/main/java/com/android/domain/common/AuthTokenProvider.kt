package com.android.domain.common

object AuthTokenProvider {
    @Volatile private var token: String? = null

    fun setToken(newToken: String?) {
        token = newToken
    }

    fun getToken(): String? = token
}
