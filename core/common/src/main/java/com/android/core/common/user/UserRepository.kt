package com.android.core.common.user

import com.android.core.common.Resource
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserType

interface UserRepository {
    suspend fun getCurrentUser(forceRefresh: Boolean = false): Resource<CurrentUser>
    /** Always a live read: the point of asking is to notice an access change made on the web. */
    suspend fun getSessionAccess(): Resource<SessionAccess>
    suspend fun getUserType(): UserType
    suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser>
    suspend fun uploadImage(imageBytes: ByteArray, filename: String = "profile_image.jpg"): Resource<UploadImage>
    fun clearCache()
}
