package com.android.domain.usecase.user

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetCurrentUserUseCase(
    private val userRepository: UserRepository
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<CurrentUser>> = flow {
        emit(Resource.Loading())

        val result = userRepository.getCurrentUser(forceRefresh)
        emit(result)
    }
}

