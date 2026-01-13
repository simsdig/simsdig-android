package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.UpdateCurrentUserRequest

interface UserRepository {
    suspend fun getCurrentUser(forceRefresh: Boolean = false): Resource<CurrentUser>
    suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser>
    fun clearCache()
}