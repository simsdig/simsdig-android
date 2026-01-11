package com.android.data.mapper

import com.android.data.source.remote.dto.response.Session
import com.android.data.source.remote.dto.response.SessionResponse
import com.android.data.source.remote.dto.response.UserAuth
import com.android.domain.model.session.SessionResp

fun SessionResponse.toDomain(): SessionResp {
    return SessionResp(
        session = session?.toDomain(),
        user = user?.toDomain()
    )
}

fun Session.toDomain(): com.android.domain.model.session.Session {
    return com.android.domain.model.session.Session(
        ipAddress = ipAddress,
        userAgent = userAgent,
        id = id,
        userId = userId,
        expiresAt = expiresAt,
        token = token
    )
}

fun UserAuth.toDomain(): com.android.domain.model.session.UserAuth {
    return com.android.domain.model.session.UserAuth(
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