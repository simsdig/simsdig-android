package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.user.UserRepository

class SignOutUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val pushTokenLifecycle: PushTokenLifecycle
) {
    suspend operator fun invoke(success: Boolean = true): Resource<Boolean> {
        return try {
            // First, while the session is still live: the delete is authenticated by the very
            // session sign-out is about to destroy, so running it afterwards leaves the row on the
            // backend and this device keeps receiving the previous user's notifications.
            pushTokenLifecycle.onSignedOut()
            authRepository.signOut(success)
            userRepository.clearCache()
            Resource.Success(true)
        } catch (e: Exception){
            Resource.Error(e.message ?: "An unexpected error occurred")
        }
    }
}
