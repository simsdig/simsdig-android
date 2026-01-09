package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.session.SessionResp

interface AuthRepository {
    suspend fun getSession(): Resource<SessionResp>

    suspend fun signOut(
        success: Boolean = true
    ): Resource<Boolean>
}