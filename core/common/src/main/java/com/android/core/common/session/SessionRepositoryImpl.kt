package com.android.core.common.session

import com.android.core.common.AuthTokenProvider
import com.android.core.common.access.Ability
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient

class SessionRepositoryImpl(
    private val authPreferences: AuthPreferences,
    private val okHttpClient: OkHttpClient
) : SessionRepository {

    override suspend fun getToken(): String? {
        return authPreferences.getToken()
    }

    override suspend fun saveToken(token: String) {
        AuthTokenProvider.setToken(token)
        authPreferences.saveToken(token)
    }

    override suspend fun saveSession(
        token: String,
        sessionData: String?,
        userId: String?,
        userName: String?,
        userEmail: String?,
        userProfile: String?,
        userType: String?
    ) {
        AuthTokenProvider.setToken(token)
        authPreferences.saveSession(
            token = token,
            sessionData = sessionData,
            userId = userId,
            userName = userName,
            userEmail = userEmail,
            userProfile = userProfile,
            userType = userType
        )
    }

    override suspend fun clearSession() {
        AuthTokenProvider.setToken(null)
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
