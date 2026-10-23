package com.android.core.common.session

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.user.UserRepository

/** Ends the session on the server (`oauth2/revoke`, which ends the app's session row) and then on the device, in that order. */
class SignOutUseCase(
    private val session: OAuthSessionManager,
    private val userRepository: UserRepository,
    private val pushTokenLifecycle: PushTokenLifecycle,
    private val cleanups: List<SignOutCleanup> = emptyList()
) {
    suspend operator fun invoke(): Resource<Boolean> {
        return try {
            pushTokenLifecycle.onSignedOut()
            session.signOut()
            userRepository.clearCache()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "An unexpected error occurred")
        } finally {
            clearAccountData()
        }
    }

    private suspend fun clearAccountData() {
        cleanups.forEach { cleanup ->
            runCatching { cleanup.onSignedOut() }
                .onFailure { e -> Log.w(TAG, "Could not clear ${cleanup::class.java.simpleName} on sign-out", e) }
        }
    }

    private companion object {
        const val TAG = "SignOutUseCase"
    }
}
