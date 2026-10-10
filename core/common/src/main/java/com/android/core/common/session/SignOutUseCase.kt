package com.android.core.common.session

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.user.UserRepository

/**
 * Ends the session on the server and on the device, in that order.
 *
 * Since SG-4 "on the server" is `oauth2/revoke` rather than Better Auth's `sign-out`: the app holds
 * an OAuth pair, that route answers 401 to it, and handing the refresh token back is what actually
 * ends the app's session row — the one the account security menu lists as this phone.
 */
class SignOutUseCase(
    private val session: OAuthSessionManager,
    private val userRepository: UserRepository,
    private val pushTokenLifecycle: PushTokenLifecycle,
    /** What the features keep per account and must delete on the way out — see [SignOutCleanup]. */
    private val cleanups: List<SignOutCleanup> = emptyList()
) {
    suspend operator fun invoke(): Resource<Boolean> {
        return try {
            // First, while the session is still live: the delete is authenticated by the very
            // session sign-out is about to destroy, so running it afterwards leaves the row on the
            // backend and this device keeps receiving the previous user's notifications.
            pushTokenLifecycle.onSignedOut()
            session.signOut()
            userRepository.clearCache()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "An unexpected error occurred")
        } finally {
            // Whatever happened above: both callers leave for the sign-in screen even when this
            // answers an error, so the account's copies have to be gone either way.
            clearAccountData()
        }
    }

    /**
     * Each store on its own: one that cannot be emptied is logged and passed over, so neither the
     * sign-out nor the stores after it depend on it. Runs before the caller drops the cached user,
     * so a store can still tell whose data it holds.
     */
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
