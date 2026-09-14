package com.android.core.common.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class AuthPreferences(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        /**
         * Only ever removed now. It held the plaintext session token until SG-4; the credential is
         * an OAuth pair in the encrypted store since, and nothing writes this key any more — [clear]
         * keeps naming it so the first launch after the update drops what an older build left on
         * disk.
         */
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

        // The sign-in request the browser is currently holding the other half of (SG-4). See
        // com.android.core.common.oauth.PendingAuthorization for why a verifier may live here.
        private val OAUTH_STATE_KEY = stringPreferencesKey("oauth_state")
        private val OAUTH_CODE_VERIFIER_KEY = stringPreferencesKey("oauth_code_verifier")
        private val OAUTH_BASE_URL_KEY = stringPreferencesKey("oauth_base_url")
        private val OAUTH_STARTED_AT_KEY = longPreferencesKey("oauth_started_at")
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

    /**
     * Who is signed in, without a session token next to it (SG-4).
     *
     * `saveSession` used to write both in one edit, because the token was the session. The
     * credential is an OAuth pair in the encrypted store now, and this file must never hold a copy
     * of it — so the token half of that method is gone, and identity is written on its own.
     */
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

    // Pending OAuth authorization (SG-4)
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
            // A sign-in still in flight is deliberately NOT cleared here. The splash calls this
            // whenever it finds no session — which is exactly the state the app is in while the
            // user is signing in inside the browser. If the process is killed meanwhile, the App
            // Link cold-starts the app through the splash, and clearing the verifier there would
            // throw away a sign-in that succeeded. The record cannot be misused by whoever signs
            // in next: the callback has to carry its `state`, a new sign-in overwrites it, and it
            // expires on its own. See `clearPendingAuthorization` for the one explicit eraser.
        }
    }

    suspend fun clearBaseUrl() {
        dataStore.edit { prefs ->
            prefs.remove(SCHOOL_BASE_URL_KEY)
        }
    }
}
