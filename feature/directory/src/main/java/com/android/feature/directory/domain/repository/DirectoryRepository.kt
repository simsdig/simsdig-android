package com.android.feature.directory.domain.repository

import com.android.core.common.Resource
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.model.DirectoryUserDetail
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

    /**
     * The full record for one person.
     *
     * The role-scoped detail endpoint is the base — it is gated on the same permission that opened
     * the list, so it always answers. [withAccount] additionally reads `GET /api/users/{userId}`
     * for the account fields and the roles; pass it only when the session holds `manage:user`. If
     * that second read fails the base record is still emitted, minus the roles.
     */
    fun getPersonDetail(
        kind: DirectoryKind,
        profileId: String,
        userId: String,
        withAccount: Boolean,
    ): Flow<Resource<DirectoryUserDetail>>

    /**
     * Writes an admin edit through `PATCH /api/users/{userId}` (permission `manage:user`).
     *
     * [body] carries only the keys the operator touched; assembling it is the edit screen's job,
     * since only it knows what changed. A rejection comes back as [Resource.Error] with
     * `fieldErrors` filled from the envelope's `errors[]`, so the caller can put each message on
     * its own input instead of raising one banner.
     */
    fun updatePerson(userId: String, body: CurrentUserRequest): Flow<Resource<Unit>>
}
