package com.android.core.common.session

import kotlinx.coroutines.flow.Flow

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

    suspend fun getCachedUserType(): String?

    fun getUserTypeFlow(): Flow<String?>

    suspend fun saveUserName(name: String)

    suspend fun saveUserProfile(profile: String)

    suspend fun saveUserType(type: String)

    suspend fun savePermissions(permissions: List<String>)

    suspend fun getPermissions(): List<String>

    fun getPermissionsFlow(): Flow<List<String>>

    suspend fun saveRoles(roles: List<String>)

    suspend fun getRoles(): List<String>

    fun getRolesFlow(): Flow<List<String>>

    fun hasPermission(permission: String): Flow<Boolean>

    suspend fun saveBaseUrl(url: String)

    suspend fun getBaseUrl(): String?

    suspend fun clearBaseUrl()
}
