package com.android.core.common.user.mapper

import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.remote.dto.response.GetSessionAccessResponse

object SessionAccessMapper {

    fun toDomain(response: GetSessionAccessResponse): SessionAccess? {
        val result = response.result ?: return null

        return SessionAccess(
            roles = result.roles.orEmpty().filterNotNull(),
            permissions = result.permissions.orEmpty().filterNotNull(),
            isHomeroomTeacher = result.isHomeroomTeacher ?: false
        )
    }
}
