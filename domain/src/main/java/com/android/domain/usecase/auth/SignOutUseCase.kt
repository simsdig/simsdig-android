package com.android.domain.usecase.auth

import com.android.domain.common.Resource
import com.android.domain.repository.AuthRepository

class SignOutUseCase(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(success: Boolean = true): Resource<Boolean> {
        return authRepository.signOut(success)
    }
}

