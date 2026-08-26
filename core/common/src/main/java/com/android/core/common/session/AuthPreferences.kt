package com.android.core.common.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class AuthPreferences(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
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
    }

    // Theme preference operations (persisted independently of session)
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

    /**
     * The last versionCode whose what's-new note the user closed, or null on a device that has
     * never recorded one - which is how a fresh install is told apart from an update.
     *
     * Device state, not session state: [clear] leaves it alone on purpose, the same way the theme
     * survives a sign-out. Signing in as somebody else does not make the release notes new again.
     */
    suspend fun getWhatsNewSeenVersion(): Int? {
        val prefs = dataStore.data.first()
        return prefs[WHATS_NEW_SEEN_VERSION_KEY]
    }

    suspend fun saveWhatsNewSeenVersion(versionCode: Int) {
        dataStore.edit { prefs ->
            prefs[WHATS_NEW_SEEN_VERSION_KEY] = versionCode
        }
    }

    // Token operations
    suspend fun saveToken(token: String) {
        dataStore.edit { prefs ->
            prefs[TOKEN_KEY] = token
        }
    }

    suspend fun getToken(): String? {
        val prefs = dataStore.data.first()
        return prefs[TOKEN_KEY]
    }

    fun getTokenFlow(): Flow<String?> {
        return dataStore.data.map { prefs ->
            prefs[TOKEN_KEY]
        }
    }

    // Session data operations
    suspend fun saveSessionData(sessionData: String) {
        dataStore.edit { prefs ->
            prefs[SESSION_DATA_KEY] = sessionData
        }
    }

    suspend fun getSessionData(): String? {
        val prefs = dataStore.data.first()
        return prefs[SESSION_DATA_KEY]
    }

    // User operations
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

    /**
     * The profile image is written from one screen (the edit form's upload) and read on others
     * (home, profile), so a one-shot read only lands there by luck of the timing — the upload's
     * write can finish after the screen that shows the avatar has already read. Observe this
     * instead of [getUserProfile] wherever the avatar is on screen.
     */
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

    // Permissions operations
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

    // Roles operations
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

    suspend fun saveSession(
        token: String,
        sessionData: String? = null,
        userId: String? = null,
        userName: String? = null,
        userEmail: String? = null,
        userProfile: String? = null,
        userType: String? = null
    ) {
        dataStore.edit { prefs ->
            prefs[TOKEN_KEY] = token
            sessionData?.let { prefs[SESSION_DATA_KEY] = it }
            userId?.let { prefs[USER_ID_KEY] = it }
            userName?.let { prefs[USER_NAME_KEY] = it }
            userEmail?.let { prefs[USER_EMAIL_KEY] = it }
            userProfile?.let { prefs[USER_PROFILE_KEY] = it }
            userType?.let { prefs[USER_TYPE_KEY] = it }
        }
    }

    // Check if user is logged in
    suspend fun isLoggedIn(): Boolean {
        return getToken()?.isNotEmpty() == true
    }

    // Base URL operations
    suspend fun saveBaseUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[SCHOOL_BASE_URL_KEY] = url
        }
    }

    suspend fun getBaseUrl(): String? {
        val prefs = dataStore.data.first()
        return prefs[SCHOOL_BASE_URL_KEY]
    }

    // Clear session data but preserve school BASE_URL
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
        }
    }

    suspend fun clearBaseUrl() {
        dataStore.edit { prefs ->
            prefs.remove(SCHOOL_BASE_URL_KEY)
        }
    }
}
