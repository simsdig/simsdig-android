package com.android.data.repository

import com.android.data.mapper.CurrentUserMapper
import com.android.data.mapper.UpdateCurrentUserMapper
import com.android.data.mapper.UploadImageMapper
import com.android.data.source.local.datastore.AuthPreferences
import com.android.data.source.remote.retrofit.UserApiService
import com.android.domain.common.Resource
import com.android.domain.common.ProfileUpdateEvent
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.model.currentuser.UploadImage
import com.android.domain.model.currentuser.UserType
import com.android.domain.repository.UserRepository
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import android.util.Base64
import android.util.Log

class UserRepositoryImpl(
    private val apiService: UserApiService,
    private val authPreferences: AuthPreferences
) : UserRepository {
    private var cachedUser: CurrentUser? = null
    private var cacheTimestamp: Long = 0
    private val cacheValidityDuration = 5 * 60 * 1000L // 5 minutes

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        if (!forceRefresh && isCacheValid()) {
            return Resource.Success(cachedUser!!)
        }

        return try {
            val response = apiService.getCurrentUser()

            if (response.success == true) {
                val currentUser = CurrentUserMapper.toDomain(response)
                if (currentUser != null) {

                    cachedUser = currentUser
                    cacheTimestamp = System.currentTimeMillis()

                    authPreferences.saveUserType(currentUser.type.name)

                    Resource.Success(currentUser)
                } else {
                    Resource.Error("Failed to parse user data")
                }
            } else {
                Resource.Error(response.message ?: "Unknown error occurred")
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "An unexpected error occurred")
        }
    }

    override suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser> {
        return try {
            val requestDto = UpdateCurrentUserMapper.toRequest(request)
            val response = apiService.updateCurrentUser(requestDto)

            if (response.success == true) {
                val currentUser = CurrentUserMapper.toDomain(response)
                if (currentUser != null) {

                    cachedUser = currentUser
                    cacheTimestamp = System.currentTimeMillis()

                    ProfileUpdateEvent.notifyProfileUpdated()

                    Resource.Success(currentUser)
                } else {
                    Resource.Error("Failed to parse user data")
                }
            } else {
                Resource.Error(response.message ?: "Unknown error occurred")
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "An unexpected error occurred")
        }
    }

    override suspend fun uploadImage(image: String, filename: String): Resource<UploadImage> {
        return try {
            val imageBytes = Base64.decode(image, Base64.DEFAULT)

            val requestBody = imageBytes.toRequestBody(
                contentType = "image/jpeg".toMediaTypeOrNull(),
                offset = 0,
                byteCount = imageBytes.size
            )

            val imagePart = MultipartBody.Part.createFormData(
                name = "image",
                filename = filename,
                body = requestBody
            )

            Log.d("UserRepositoryImpl", "Multipart created - Field: image, Filename: $filename")

            val response = apiService.uploadImage(imagePart)

            if (response.success == true) {
                val uploadImage = UploadImageMapper.toDomain(response)
                if (uploadImage != null) {
                    // Clear cache to force fresh data fetch with new image
                    cachedUser = null
                    cacheTimestamp = 0
                    Log.d("UserRepositoryImpl", "Image uploaded successfully, cache cleared")

                    // Notify other screens about profile image update
                    ProfileUpdateEvent.notifyProfileUpdated()
                    Log.d("UserRepositoryImpl", "Profile update event sent after image upload")

                    Resource.Success(uploadImage)
                } else {
                    Resource.Error("Failed to parse upload image response")
                }
            } else {
                val errorMsg = response.message ?: "Failed to upload image"
                Log.e("UserRepositoryImpl", "Upload failed: $errorMsg")
                Resource.Error(errorMsg)
            }
        } catch (e: Exception) {
            Log.e("UserRepositoryImpl", "Exception during image upload", e)
            val errorMessage = when {
                e.message?.contains("400") == true -> "Format file tidak valid atau request tidak sesuai"
                e.message?.contains("401") == true -> "Sesi telah berakhir, silakan login kembali"
                e.message?.contains("403") == true -> "Akses ditolak, silakan login kembali"
                e.message?.contains("500") == true -> "Terjadi kesalahan server"
                e.message?.contains("timeout") == true -> "Koneksi timeout, coba lagi"
                else -> e.message ?: "Terjadi kesalahan saat upload gambar"
            }
            Resource.Error(errorMessage)
        }
    }

    override fun clearCache() {
        cachedUser = null
        cacheTimestamp = 0
        Log.d("UserRepositoryImpl", "Cache cleared manually")
    }

    private fun isCacheValid(): Boolean {
        val isValid = cachedUser != null && (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration
        return isValid
    }

    override suspend fun getUserType(): UserType {
        val typeString = authPreferences.getUserType()
        return UserType.fromString(typeString)
    }
}

