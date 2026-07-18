package com.android.core.common.session.mapper

import com.android.core.common.session.model.SessionResp
import com.android.core.common.session.remote.dto.response.Session
import com.android.core.common.session.remote.dto.response.SessionResponse
import com.android.core.common.session.remote.dto.response.UserAuth

object AuthMapper {

    fun toDomain(response: SessionResponse): SessionResp {
        return SessionResp(
            session = response.session?.toDomain(),
            user = response.user?.toDomain()
        )
    }

    private fun Session.toDomain(): com.android.core.common.session.model.Session {
        return com.android.core.common.session.model.Session(
            ipAddress = ipAddress,
            userAgent = userAgent,
            id = id,
            userId = userId,
            expiresAt = expiresAt,
            token = token
        )
    }

    private fun UserAuth.toDomain(): com.android.core.common.session.model.UserAuth {
        return com.android.core.common.session.model.UserAuth(
            emailVerified = emailVerified,
            image = image,
            secondaryEmail = secondaryEmail,
            permissions = permissions,
            roles = roles,
            name = name,
            active = active,
            id = id,
            email = email
        )
    }
}
