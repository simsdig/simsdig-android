package com.android.core.common.session

import com.android.core.common.access.Ability
import kotlinx.coroutines.flow.Flow

interface SessionRepository {

    /**
     * The credential this device holds, or null when nobody is signed in.
     *
     * Since SG-4 that is the stored OAuth access token, read from the encrypted store rather than
     * from preferences. Callers use it the way they always have — as the answer to "is there a
     * session" — and it is [com.android.core.network.AuthInterceptor], not any of them, that puts
     * it on a request.
     */
    suspend fun getToken(): String?

    /**
     * Records who is signed in. There is no token parameter and no `saveToken`: the pair belongs to
     * the encrypted store, and a copy of it in preferences is exactly what SG-4 removed.
     */
    suspend fun saveIdentity(
        userId: String? = null,
        userName: String? = null,
        userEmail: String? = null,
        userProfile: String? = null,
        userType: String? = null
    )

    suspend fun clearSession()

    /** Identity for anything a feature persists per user on a device more than one person signs into. */
    suspend fun getCachedUserId(): String?

    suspend fun getCachedUserName(): String?

    suspend fun getCachedUserEmail(): String?

    /**
     * Emits the stored profile image path, so an avatar on screen follows a new upload.
     *
     * There is deliberately no one-shot counterpart: the image is written by the edit form after
     * its upload returns, and a screen that read it once showed whatever was there at the moment it
     * happened to look — which is how home kept displaying the previous photo.
     */
    fun getUserProfileFlow(): Flow<String?>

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

    /**
     * The current user's resolved [Ability] (CASL-style `manage`/`all` wildcard matching over
     * [getPermissionsFlow]), mirroring iOS/web's permission gating. Prefer this over
     * [hasPermission] for new gating — it understands `manage:<subject>` and `<action>:all`
     * wildcards, not just the literal `manage:all` superadmin case.
     */
    fun getAbilityFlow(): Flow<Ability>

    suspend fun saveBaseUrl(url: String)

    suspend fun getBaseUrl(): String?

    suspend fun clearBaseUrl()
}
