package com.android.data.repository

import com.android.data.mapper.CurrentUserMapper
import com.android.data.mapper.UpdateCurrentUserMapper
import com.android.data.source.remote.retrofit.UserApiService
import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.repository.UserRepository

class UserRepositoryImpl(
    private val apiService: UserApiService
) : UserRepository {
    private var cachedUser: CurrentUser? = null
    private var cacheTimestamp: Long = 0
    private val cacheValidityDuration = 5 * 60 * 1000L

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        if (!forceRefresh && isCacheValid()) {
            cachedUser?.let {
                return Resource.Success(it)
            }
        }

        return try {
            val response = apiService.getCurrentUser()

            if (response.success == true) {
                val currentUser = CurrentUserMapper.toDomain(response)
                if (currentUser != null) {

                    cachedUser = currentUser
                    cacheTimestamp = System.currentTimeMillis()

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

    override fun clearCache() {
        cachedUser = null
        cacheTimestamp = 0
    }

    private fun isCacheValid(): Boolean {
        return cachedUser != null &&
               (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration
    }
}

