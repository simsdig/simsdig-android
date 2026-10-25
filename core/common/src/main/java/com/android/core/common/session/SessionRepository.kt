package com.android.core.common.session

import com.android.core.common.access.Ability
import kotlinx.coroutines.flow.Flow

interface SessionRepository {

    suspend fun getToken(): String?

    /** Records who is signed in. There is no token parameter: the pair belongs to the encrypted store. */
    suspend fun saveIdentity(
        userId: String? = null,
        userName: String? = null,
        userEmail: String? = null,
        userProfile: String? = null,
        userType: String? = null
    )

    suspend fun clearSession()

    suspend fun getCachedUserId(): String?

    suspend fun getCachedUserName(): String?

    suspend fun getCachedUserEmail(): String?

    fun getUserProfileFlow(): Flow<String?>

    suspend fun getCachedUserType(): String?

    fun getUserTypeFlow(): Flow<String?>

    fun getSessionIdentityFlow(): Flow<SessionIdentity>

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

    fun getAbilityFlow(): Flow<Ability>

    suspend fun saveBaseUrl(url: String)

    suspend fun getBaseUrl(): String?

    suspend fun clearBaseUrl()
}
