package com.android.data.repository

import android.content.ContentValues.TAG
import com.android.data.mapper.CurrentUserMapper
import com.android.data.mapper.UpdateCurrentUserMapper
import com.android.data.mapper.UploadImageMapper
import com.android.data.source.local.datastore.AuthPreferences
import com.android.data.source.remote.retrofit.UserApiService
import com.android.data.utils.ErrorMessages
import com.android.data.utils.retryWithBackoff
import com.android.domain.common.Resource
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
    private companion object { const val TAG = "UserRepositoryImpl" }

    private var cachedUser: CurrentUser? = null
    private var cacheTimestamp: Long = 0
    private val cacheValidityDuration = 5 * 60 * 1000L // 5 minutes

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        if (!forceRefresh && isCacheValid()) {
            Log.d(TAG, "getCurrentUser: returning cached user, type=${cachedUser?.type}")
            return Resource.Success(cachedUser!!)
        }

        return try {
            Log.d(TAG, "getCurrentUser: fetching from API (forceRefresh=$forceRefresh)")
            val response = retryWithBackoff { apiService.getCurrentUser() }

            if (response.success == true) {
                val currentUser = CurrentUserMapper.toDomain(response)
                if (currentUser != null) {

                    cachedUser = currentUser
                    cacheTimestamp = System.currentTimeMillis()

                    Log.d(TAG, "getCurrentUser: success, type=${currentUser.type}, saving to DataStore")
                    authPreferences.saveUserType(currentUser.type.name)

                    Resource.Success(currentUser)
                } else {
                    Log.w(TAG, "getCurrentUser: parse error, response.result=${response.result}")
                    Resource.Error(ErrorMessages.PARSE_ERROR)
                }
            } else {
                Log.w(TAG, "getCurrentUser: API returned success=false, msg=${response.message}")
                Resource.Error(response.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
        } catch (e: Exception) {
            Log.e(TAG, "getCurrentUser: exception", e)
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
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

                    Resource.Success(currentUser)
                } else {
                    Resource.Error(ErrorMessages.PARSE_ERROR)
                }
            } else {
                Resource.Error(response.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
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

                    Resource.Success(uploadImage)
                } else {
                    Resource.Error(ErrorMessages.PARSE_ERROR)
                }
            } else {
                val errorMsg = response.message ?: ErrorMessages.UPLOAD_FAILED
                Log.e("UserRepositoryImpl", "Upload failed: $errorMsg")
                Resource.Error(errorMsg)
            }
        } catch (e: Exception) {
            Log.e("UserRepositoryImpl", "Exception during image upload", e)
            val errorMessage = when {
                e.message?.contains("400") == true -> ErrorMessages.INVALID_FORMAT
                e.message?.contains("401") == true -> ErrorMessages.SESSION_EXPIRED
                e.message?.contains("403") == true -> ErrorMessages.ACCESS_DENIED
                e.message?.contains("500") == true -> ErrorMessages.SERVER_ERROR
                e.message?.contains("timeout") == true -> ErrorMessages.CONNECTION_TIMEOUT
                else -> e.message ?: ErrorMessages.UPLOAD_FAILED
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
        val userType = UserType.fromString(typeString)
        Log.d(TAG, "getUserType: raw='$typeString' -> $userType")
        return userType
    }
}

