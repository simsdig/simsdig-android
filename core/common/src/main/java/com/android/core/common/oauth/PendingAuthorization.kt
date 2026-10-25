package com.android.core.common.oauth

import com.android.core.common.session.AuthPreferences

/** The half of a sign-in kept while the browser has the other half. It must outlive the process: Android may kill the app while the user types a password. */
data class PendingAuthorization(
    val state: String,
    val codeVerifier: String,
    val baseUrl: String,
    val startedAtMillis: Long,
) {

    fun isExpired(nowMillis: Long): Boolean = nowMillis - startedAtMillis > LIFETIME_MILLIS

    companion object {
        /** Ten minutes, which is what SG-2 gives an authorization code. */
        const val LIFETIME_MILLIS: Long = 10 * 60 * 1000L
    }
}

interface PendingAuthorizationStore {

    suspend fun save(pending: PendingAuthorization)

    suspend fun load(nowMillis: Long): PendingAuthorization?

    suspend fun clear()
}

class DataStorePendingAuthorizationStore(
    private val preferences: AuthPreferences,
) : PendingAuthorizationStore {

    override suspend fun save(pending: PendingAuthorization) {
        preferences.savePendingAuthorization(
            state = pending.state,
            codeVerifier = pending.codeVerifier,
            baseUrl = pending.baseUrl,
            startedAtMillis = pending.startedAtMillis,
        )
    }

    override suspend fun load(nowMillis: Long): PendingAuthorization? {
        val state = preferences.getPendingAuthorizationState() ?: return null
        val verifier = preferences.getPendingAuthorizationVerifier() ?: return null
        val baseUrl = preferences.getPendingAuthorizationBaseUrl() ?: return null
        val startedAt = preferences.getPendingAuthorizationStartedAt() ?: return null

        val pending = PendingAuthorization(state, verifier, baseUrl, startedAt)
        if (pending.isExpired(nowMillis)) {
            clear()
            return null
        }

        return pending
    }

    override suspend fun clear() {
        preferences.clearPendingAuthorization()
    }
}
