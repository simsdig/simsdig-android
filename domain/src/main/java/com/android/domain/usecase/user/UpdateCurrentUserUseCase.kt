package com.android.domain.usecase.user

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class UpdateCurrentUserUseCase(
    private val userRepository: UserRepository
) {
    operator fun invoke(request: UpdateCurrentUserRequest): Flow<Resource<CurrentUser>> = flow {
        emit(Resource.Loading())

        val result = userRepository.updateCurrentUser(request)
        emit(result)
    }
}

