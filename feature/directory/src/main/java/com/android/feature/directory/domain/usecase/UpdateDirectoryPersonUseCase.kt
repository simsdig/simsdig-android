package com.android.feature.directory.domain.usecase

import com.android.core.common.Resource
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.feature.directory.domain.repository.DirectoryRepository
import kotlinx.coroutines.flow.Flow

class UpdateDirectoryPersonUseCase(
    private val repository: DirectoryRepository,
) {
    operator fun invoke(userId: String, body: CurrentUserRequest): Flow<Resource<Unit>> =
        repository.updatePerson(userId = userId, body = body)
}
