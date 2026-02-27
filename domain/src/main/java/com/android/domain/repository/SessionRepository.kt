package com.android.domain.repository

interface SessionRepository {

    suspend fun getToken(): String?

    suspend fun saveToken(token: String)

    suspend fun saveSession(
        token: String,
        sessionData: String? = null,
        userId: String? = null,
        userName: String? = null,
        userEmail: String? = null,
        userProfile: String? = null,
        userType: String? = null
    )

    suspend fun clearSession()

    suspend fun getCachedUserName(): String?

    suspend fun getCachedUserEmail(): String?

    suspend fun getCachedUserProfile(): String?

    suspend fun saveUserName(name: String)

    suspend fun saveUserProfile(profile: String)

    suspend fun saveUserType(type: String)
}
