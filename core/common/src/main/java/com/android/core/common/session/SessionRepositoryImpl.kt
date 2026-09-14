package com.android.core.common.session

import com.android.core.common.AuthTokenProvider
import com.android.core.common.access.Ability
import com.android.core.common.oauth.TokenStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient

class SessionRepositoryImpl(
    private val authPreferences: AuthPreferences,
    private val tokenStore: TokenStore,
    private val okHttpClient: OkHttpClient
) : SessionRepository {

    override suspend fun getToken(): String? {
        return tokenStore.load()?.accessToken
    }

    override suspend fun saveIdentity(
        userId: String?,
        userName: String?,
        userEmail: String?,
        userProfile: String?,
        userType: String?
    ) {
        authPreferences.saveIdentity(
            userId = userId,
            userName = userName,
            userEmail = userEmail,
            userProfile = userProfile,
            userType = userType
        )
    }

    /**
     * Drops everything this device knows about the person who was signed in.
     *
     * The tokens go with it. They are the session since SG-4, and leaving them behind would let the
     * next request mint a new access token for an account the app has just forgotten. The
     * connection pool is evicted last so no socket carries the old credential's TLS session into
     * the next sign-in.
     */
    override suspend fun clearSession() {
        AuthTokenProvider.setToken(null)
        tokenStore.clear()
        authPreferences.clear()
        okHttpClient.connectionPool.evictAll()
    }

    override suspend fun getCachedUserId(): String? {
        return authPreferences.getUserId()
    }

    override suspend fun getCachedUserName(): String? {
        return authPreferences.getUserName()
    }

    override suspend fun getCachedUserEmail(): String? {
        return authPreferences.getUserEmail()
    }

    override fun getUserProfileFlow(): Flow<String?> {
        return authPreferences.getUserProfileFlow()
    }

    override suspend fun getCachedUserType(): String? {
        return authPreferences.getUserType()
    }

    override fun getUserTypeFlow(): Flow<String?> {
        return authPreferences.getUserTypeFlow()
    }

    override suspend fun saveUserName(name: String) {
        authPreferences.saveUserName(name)
    }

    override suspend fun saveUserProfile(profile: String) {
        authPreferences.saveUserProfile(profile)
    }

    override suspend fun saveUserType(type: String) {
        authPreferences.saveUserType(type)
    }

    override suspend fun savePermissions(permissions: List<String>) {
        authPreferences.savePermissions(permissions)
    }

    override suspend fun getPermissions(): List<String> {
        return authPreferences.getPermissions()
    }

    override fun getPermissionsFlow(): Flow<List<String>> {
        return authPreferences.getPermissionsFlow()
    }

    override suspend fun saveRoles(roles: List<String>) {
        authPreferences.saveRoles(roles)
    }

    override suspend fun getRoles(): List<String> {
        return authPreferences.getRoles()
    }

    override fun getRolesFlow(): Flow<List<String>> {
        return authPreferences.getRolesFlow()
    }

    override fun hasPermission(permission: String): Flow<Boolean> {
        return getPermissionsFlow().map { permissions ->
            "manage:all" in permissions || permission in permissions
        }
    }

    override fun getAbilityFlow(): Flow<Ability> {
        return getPermissionsFlow().map { permissions -> Ability.from(permissions) }
    }

    override suspend fun saveBaseUrl(url: String) {
        authPreferences.saveBaseUrl(url)
    }

    override suspend fun getBaseUrl(): String? {
        return authPreferences.getBaseUrl()
    }

    override suspend fun clearBaseUrl() {
        authPreferences.clearBaseUrl()
    }
}
