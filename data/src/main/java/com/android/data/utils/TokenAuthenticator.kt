package com.android.data.utils

import android.util.Log
import com.android.data.source.local.datastore.AuthPreferences
import com.android.data.source.remote.dto.response.SessionResponse
import com.android.data.utils.Constant
import com.android.domain.common.SessionExpiredEvent
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.util.concurrent.TimeUnit

class TokenAuthenticator(
    private val authPreferences: AuthPreferences,
    private val gson: Gson
) : Authenticator {

    companion object {
        private const val TAG = "TokenAuthenticator"
        private const val MAX_RETRY = 1
    }

    private val mutex = Mutex()

    private val refreshClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        // Prevent infinite retry loop
        if (response.responseCount >= MAX_RETRY + 1) {
            handleSessionExpired()
            return null
        }

        return runBlocking {
            mutex.withLock {
                val currentToken = AuthTokenProvider.getToken()
                val failedToken = response.request.header("Authorization")
                    ?.removePrefix("Bearer ")

                // Token was already refreshed by another concurrent request
                if (currentToken != null && currentToken != failedToken) {
                    return@runBlocking response.request.newBuilder()
                        .header("Authorization", "Bearer $currentToken")
                        .build()
                }

                // Attempt to re-fetch session
                val newToken = tryRefreshSession()
                if (newToken != null) {
                    AuthTokenProvider.setToken(newToken)
                    authPreferences.saveToken(newToken)

                    response.request.newBuilder()
                        .header("Authorization", "Bearer $newToken")
                        .build()
                } else {
                    handleSessionExpired()
                    null
                }
            }
        }
    }

    private fun tryRefreshSession(): String? {
        return try {
            val currentToken = AuthTokenProvider.getToken() ?: return null

            val request = Request.Builder()
                .url("${Constant.BASE_URL}api/auth/get-session")
                .header("Authorization", "Bearer $currentToken")
                .header("Accept", "application/json")
                .get()
                .build()

            val response = refreshClient.newCall(request).execute()

            if (!response.isSuccessful) {
                Log.w(TAG, "Session refresh failed: HTTP ${response.code}")
                return null
            }

            val body = response.body?.string() ?: return null
            val sessionResponse = gson.fromJson(body, SessionResponse::class.java)
            val newToken = sessionResponse.session?.token

            if (newToken.isNullOrBlank()) {
                Log.w(TAG, "Session refresh returned empty token")
                return null
            }

            newToken
        } catch (e: Exception) {
            Log.e(TAG, "Session refresh error: ${e.message}")
            null
        }
    }

    private fun handleSessionExpired() {
        runBlocking {
            AuthTokenProvider.setToken(null)
            authPreferences.clear()
        }
        SessionExpiredEvent.emit()
    }
}

private val Response.responseCount: Int
    get() {
        var count = 1
        var prior = priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
