package com.android.feature.directory.domain.usecase

import com.android.core.common.Resource
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.repository.DirectoryRepository
import kotlinx.coroutines.flow.Flow

class GetDirectoryPeopleUseCase(
    private val repository: DirectoryRepository,
) {
    operator fun invoke(
        kind: DirectoryKind,
        page: Int,
        limit: Int,
        search: String? = null,
        gender: String? = null,
        employmentStatus: String? = null,
    ): Flow<Resource<DirectoryPage>> = repository.getPeople(
        kind = kind,
        page = page,
        limit = limit,
        search = search,
        gender = gender,
        employmentStatus = employmentStatus,
    )
}
