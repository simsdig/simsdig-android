package com.android.domain.usecase.auth

import com.android.domain.common.Resource
import com.android.domain.repository.AuthRepository
import com.android.domain.repository.UserRepository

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

