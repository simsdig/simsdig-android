package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.user.UserRepository

class SignOutUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(success: Boolean = true): Resource<Boolean> {
        return try {
            authRepository.signOut(success)
            userRepository.clearCache()
            Resource.Success(true)
        } catch (e: Exception){
            Resource.Error(e.message ?: "An unexpected error occurred")
        }
    }
}
