package com.android.domain.usecase.auth

import com.android.domain.common.Resource
import com.android.domain.model.session.SessionResp
import com.android.domain.repository.AuthRepository

class GetSessionUseCase(
    private val authRepository: AuthRepository
) {
    suspend fun invoke(): Resource<SessionResp>{
        return authRepository.getSession()
    }
}