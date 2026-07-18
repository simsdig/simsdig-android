package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.session.model.SessionResp

interface AuthRepository {
    suspend fun getSession(): Resource<SessionResp>

    suspend fun signOut(
        success: Boolean = true
    ): Resource<Boolean>
}
