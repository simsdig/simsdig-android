package com.android.core.common.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class AuthPreferences(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        /** Only ever removed: [clear] names it so the first launch after the update drops the plaintext session token an older build left on disk. */
        private val TOKEN_KEY = stringPreferencesKey("session_token")
        private val SESSION_DATA_KEY = stringPreferencesKey("session_data")
        private val USER_ID_KEY = stringPreferencesKey("user_id")
        private val USER_NAME_KEY = stringPreferencesKey("user_name")
        private val USER_EMAIL_KEY = stringPreferencesKey("user_email")
        private val USER_PROFILE_KEY = stringPreferencesKey("user_profile")
        private val USER_TYPE_KEY = stringPreferencesKey("user_type")
        private val USER_PERMISSIONS_KEY = stringPreferencesKey("user_permissions")
        private val USER_ROLES_KEY = stringPreferencesKey("user_roles")
        private val SCHOOL_BASE_URL_KEY = stringPreferencesKey("school_base_url")
        private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        private val WHATS_NEW_SEEN_VERSION_KEY = intPreferencesKey("whats_new_seen_version")

        private val OAUTH_STATE_KEY = stringPreferencesKey("oauth_state")
        private val OAUTH_CODE_VERIFIER_KEY = stringPreferencesKey("oauth_code_verifier")
        private val OAUTH_BASE_URL_KEY = stringPreferencesKey("oauth_base_url")
        private val OAUTH_STARTED_AT_KEY = longPreferencesKey("oauth_started_at")
    }

    suspend fun saveThemeMode(mode: String) {
        dataStore.edit { prefs ->
            prefs[THEME_MODE_KEY] = mode
        }
    }

    fun getThemeModeFlow(): Flow<String?> {
        return dataStore.data.map { prefs ->
            prefs[THEME_MODE_KEY]
        }
    }

    /** Device state, not session state: [clear] leaves it alone, like the theme. A null means a fresh install. */
    suspend fun getWhatsNewSeenVersion(): Int? {
        val prefs = dataStore.data.first()
        return prefs[WHATS_NEW_SEEN_VERSION_KEY]
    }

    suspend fun saveWhatsNewSeenVersion(versionCode: Int) {
        dataStore.edit { prefs ->
            prefs[WHATS_NEW_SEEN_VERSION_KEY] = versionCode
        }
    }

    suspend fun saveSessionData(sessionData: String) {
        dataStore.edit { prefs ->
            prefs[SESSION_DATA_KEY] = sessionData
        }
    }

    suspend fun getSessionData(): String? {
        val prefs = dataStore.data.first()
        return prefs[SESSION_DATA_KEY]
    }

    suspend fun saveUserId(userId: String) {
        dataStore.edit { prefs ->
            prefs[USER_ID_KEY] = userId
        }
    }

    suspend fun getUserId(): String? {
        val prefs = dataStore.data.first()
        return prefs[USER_ID_KEY]
    }

    suspend fun saveUserName(name: String) {
        dataStore.edit { prefs ->
            prefs[USER_NAME_KEY] = name
        }
    }

    suspend fun getUserName(): String? {
        val prefs = dataStore.data.first()
        return prefs[USER_NAME_KEY]
    }

    suspend fun saveUserEmail(email: String) {
        dataStore.edit { prefs ->
            prefs[USER_EMAIL_KEY] = email
        }
    }

    suspend fun getUserEmail(): String? {
        val prefs = dataStore.data.first()
        return prefs[USER_EMAIL_KEY]
    }

    suspend fun saveUserProfile(profile: String) {
        dataStore.edit { prefs ->
            prefs[USER_PROFILE_KEY] = profile
        }
    }

    suspend fun getUserProfile(): String? {
        val prefs = dataStore.data.first()
        return prefs[USER_PROFILE_KEY]
    }

    fun getUserProfileFlow(): Flow<String?> {
        return dataStore.data.map { prefs ->
            prefs[USER_PROFILE_KEY]
        }
    }

    suspend fun saveUserType(type: String) {
        dataStore.edit { prefs ->
            prefs[USER_TYPE_KEY] = type
        }
    }

    suspend fun getUserType(): String? {
        val prefs = dataStore.data.first()
        return prefs[USER_TYPE_KEY]
    }

    fun getUserTypeFlow(): Flow<String?> {
        return dataStore.data.map { prefs ->
            prefs[USER_TYPE_KEY]
        }
    }

    suspend fun savePermissions(permissions: List<String>) {
        dataStore.edit { prefs ->
            prefs[USER_PERMISSIONS_KEY] = permissions.joinToString(",")
        }
    }

    suspend fun getPermissions(): List<String> {
        val prefs = dataStore.data.first()
        val raw = prefs[USER_PERMISSIONS_KEY] ?: return emptyList()
        return if (raw.isBlank()) emptyList() else raw.split(",")
    }

    fun getPermissionsFlow(): Flow<List<String>> {
        return dataStore.data.map { prefs ->
            val raw = prefs[USER_PERMISSIONS_KEY] ?: ""
            if (raw.isBlank()) emptyList() else raw.split(",")
        }
    }

    suspend fun saveRoles(roles: List<String>) {
        dataStore.edit { prefs ->
            prefs[USER_ROLES_KEY] = roles.joinToString(",")
        }
    }

    suspend fun getRoles(): List<String> {
        val prefs = dataStore.data.first()
        val raw = prefs[USER_ROLES_KEY] ?: return emptyList()
        return if (raw.isBlank()) emptyList() else raw.split(",")
    }

    fun getRolesFlow(): Flow<List<String>> {
        return dataStore.data.map { prefs ->
            val raw = prefs[USER_ROLES_KEY] ?: ""
            if (raw.isBlank()) emptyList() else raw.split(",")
        }
    }

    /** Identity is written on its own: this file must never hold a copy of the OAuth tokens (SG-4). */
    suspend fun saveIdentity(
        userId: String? = null,
        userName: String? = null,
        userEmail: String? = null,
        userProfile: String? = null,
        userType: String? = null
    ) {
        dataStore.edit { prefs ->
            userId?.let { prefs[USER_ID_KEY] = it }
            userName?.let { prefs[USER_NAME_KEY] = it }
            userEmail?.let { prefs[USER_EMAIL_KEY] = it }
            userProfile?.let { prefs[USER_PROFILE_KEY] = it }
            userType?.let { prefs[USER_TYPE_KEY] = it }
        }
    }

    suspend fun saveBaseUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[SCHOOL_BASE_URL_KEY] = url
        }
    }

    suspend fun getBaseUrl(): String? {
        val prefs = dataStore.data.first()
        return prefs[SCHOOL_BASE_URL_KEY]
    }

    /** Emits only when the account or the school changes, not on every other write to this store. */
    fun getSessionIdentityFlow(): Flow<SessionIdentity> {
        return dataStore.data.map { prefs ->
            SessionIdentity(userId = prefs[USER_ID_KEY], schoolBaseUrl = prefs[SCHOOL_BASE_URL_KEY])
        }.distinctUntilChanged()
    }

    suspend fun savePendingAuthorization(
        state: String,
        codeVerifier: String,
        baseUrl: String,
        startedAtMillis: Long
    ) {
        dataStore.edit { prefs ->
            prefs[OAUTH_STATE_KEY] = state
            prefs[OAUTH_CODE_VERIFIER_KEY] = codeVerifier
            prefs[OAUTH_BASE_URL_KEY] = baseUrl
            prefs[OAUTH_STARTED_AT_KEY] = startedAtMillis
        }
    }

    suspend fun getPendingAuthorizationState(): String? {
        return dataStore.data.first()[OAUTH_STATE_KEY]
    }

    suspend fun getPendingAuthorizationVerifier(): String? {
        return dataStore.data.first()[OAUTH_CODE_VERIFIER_KEY]
    }

    suspend fun getPendingAuthorizationBaseUrl(): String? {
        return dataStore.data.first()[OAUTH_BASE_URL_KEY]
    }

    suspend fun getPendingAuthorizationStartedAt(): Long? {
        return dataStore.data.first()[OAUTH_STARTED_AT_KEY]
    }

    suspend fun clearPendingAuthorization() {
        dataStore.edit { prefs ->
            prefs.remove(OAUTH_STATE_KEY)
            prefs.remove(OAUTH_CODE_VERIFIER_KEY)
            prefs.remove(OAUTH_BASE_URL_KEY)
            prefs.remove(OAUTH_STARTED_AT_KEY)
        }
    }

    suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(TOKEN_KEY)
            prefs.remove(SESSION_DATA_KEY)
            prefs.remove(USER_ID_KEY)
            prefs.remove(USER_NAME_KEY)
            prefs.remove(USER_EMAIL_KEY)
            prefs.remove(USER_PROFILE_KEY)
            prefs.remove(USER_TYPE_KEY)
            prefs.remove(USER_PERMISSIONS_KEY)
            prefs.remove(USER_ROLES_KEY)
            // A sign-in still in flight is deliberately NOT cleared here: the splash calls this while the user is in the browser, and a
            // process kill followed by the App Link cold start would otherwise lose a verifier for a sign-in that succeeded.
            // The record cannot be misused: the callback must carry its `state`, a new sign-in overwrites it, and it expires.
        }
    }

    suspend fun clearBaseUrl() {
        dataStore.edit { prefs ->
            prefs.remove(SCHOOL_BASE_URL_KEY)
        }
    }
}
