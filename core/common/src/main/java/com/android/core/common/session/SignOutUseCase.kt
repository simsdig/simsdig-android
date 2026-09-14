package com.android.core.common.session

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
    private val pushTokenLifecycle: PushTokenLifecycle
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
        }
    }
}
