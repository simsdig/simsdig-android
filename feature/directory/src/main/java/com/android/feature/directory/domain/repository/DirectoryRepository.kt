package com.android.feature.directory.domain.repository

import com.android.core.common.Resource
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.model.DirectoryUserDetail
import kotlinx.coroutines.flow.Flow

interface DirectoryRepository {

    fun getPeople(
        kind: DirectoryKind,
        page: Int,
        limit: Int,
        search: String? = null,
        gender: String? = null,
        employmentStatus: String? = null,
    ): Flow<Resource<DirectoryPage>>

    fun getPersonDetail(
        kind: DirectoryKind,
        profileId: String,
        userId: String,
        withAccount: Boolean,
    ): Flow<Resource<DirectoryUserDetail>>

    fun updatePerson(userId: String, body: CurrentUserRequest): Flow<Resource<Unit>>
}
