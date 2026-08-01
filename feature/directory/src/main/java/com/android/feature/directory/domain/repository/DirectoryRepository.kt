package com.android.feature.directory.domain.repository

import com.android.core.common.Resource
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import kotlinx.coroutines.flow.Flow

interface DirectoryRepository {

    /**
     * One call covers all three populations — [kind] picks the endpoint. [employmentStatus] is
     * ignored for [DirectoryKind.STUDENT], which has no such field.
     */
    fun getPeople(
        kind: DirectoryKind,
        page: Int,
        limit: Int,
        search: String? = null,
        gender: String? = null,
        employmentStatus: String? = null,
    ): Flow<Resource<DirectoryPage>>
}
