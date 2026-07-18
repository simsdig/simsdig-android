package com.android.core.common.user

import com.android.core.common.Resource
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.UserRepository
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

