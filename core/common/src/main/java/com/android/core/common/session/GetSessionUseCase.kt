package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.session.model.SessionResp

class GetSessionUseCase(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Resource<SessionResp> {
        return authRepository.getSession()
    }
}
