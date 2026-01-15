package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.model.currentuser.UploadImage

interface UserRepository {
    suspend fun getCurrentUser(forceRefresh: Boolean = false): Resource<CurrentUser>
    suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser>
    suspend fun uploadImage(image: String, filename: String = "profile_image.jpg"): Resource<UploadImage>
    fun clearCache()
}