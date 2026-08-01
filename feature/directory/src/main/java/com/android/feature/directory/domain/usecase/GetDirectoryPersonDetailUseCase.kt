package com.android.feature.directory.domain.usecase

import com.android.core.common.Resource
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.domain.repository.DirectoryRepository
import kotlinx.coroutines.flow.Flow

class GetDirectoryPersonDetailUseCase(
    private val repository: DirectoryRepository,
) {
    operator fun invoke(
        kind: DirectoryKind,
        profileId: String,
        userId: String,
        withAccount: Boolean,
    ): Flow<Resource<DirectoryUserDetail>> = repository.getPersonDetail(
        kind = kind,
        profileId = profileId,
        userId = userId,
        withAccount = withAccount,
    )
}
