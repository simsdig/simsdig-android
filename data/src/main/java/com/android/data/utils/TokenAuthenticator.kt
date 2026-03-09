package com.android.data.utils

import android.util.Log
import com.android.data.source.local.datastore.AuthPreferences
import com.android.domain.common.SessionExpiredEvent
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

class TokenAuthenticator(
    private val authPreferences: AuthPreferences,
) : Authenticator {

    companion object {
        private const val TAG = "TokenAuthenticator"
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        val path = response.request.url.encodedPath

        // Auth endpoints (get-session, sign-out) handle their own 401s via ViewModel.
        // Only emit SessionExpiredEvent for non-auth API calls where 401 genuinely
        // means the session expired mid-use.
        if (path.contains("/api/auth/")) {
            Log.d(TAG, "401 on auth endpoint ($path) — letting ViewModel handle")
            return null
        }

        Log.w(TAG, "401 received — clearing session and redirecting to login")
        runBlocking {
            AuthTokenProvider.setToken(null)
            authPreferences.clear()
        }
        SessionExpiredEvent.emit()
        return null
    }
}
