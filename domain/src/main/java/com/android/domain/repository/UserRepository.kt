package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser

interface UserRepository {
    suspend fun getCurrentUser(forceRefresh: Boolean = false): Resource<CurrentUser>
    fun clearCache()
}