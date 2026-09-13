package com.android.core.common.oauth

import com.android.core.common.session.AuthPreferences

/**
 * The half of a sign-in the app keeps while the browser has the other half.
 *
 * It has to outlive the process. The system browser is a different task and the app behind it is an
 * ordinary background app, so Android may kill it while the user is typing a password — and a
 * verifier held only in a ViewModel would be gone by the time the callback arrives, turning a
 * successful sign-in into a silent failure the user can only escape by tapping Masuk again.
 *
 * [baseUrl] travels with it because the code is exchanged at the school it was issued by, and the
 * picker's selection lives in the same ViewModel that did not survive.
 */
data class PendingAuthorization(
    val state: String,
    val codeVerifier: String,
    val baseUrl: String,
    val startedAtMillis: Long,
) {

    /**
     * True once the authorization code this request would carry could no longer be exchanged
     * anyway: the server gives a code ten minutes, and a request older than that is a browser tab
     * abandoned days ago rather than a sign-in in progress.
     */
    fun isExpired(nowMillis: Long): Boolean = nowMillis - startedAtMillis > LIFETIME_MILLIS

    companion object {
        /** Ten minutes, which is what SG-2 gives an authorization code. */
        const val LIFETIME_MILLIS: Long = 10 * 60 * 1000L
    }
}

/**
 * Where [PendingAuthorization] waits for the browser to come back.
 *
 * An interface for one reason: the only implementation writes to DataStore, which does not exist on
 * a JVM test classpath, and the sign-in flow this guards is the thing most worth testing.
 */
interface PendingAuthorizationStore {

    suspend fun save(pending: PendingAuthorization)

    /** What is waiting, or null when nothing is — including when what was waiting has expired. */
    suspend fun load(nowMillis: Long): PendingAuthorization?

    suspend fun clear()
}

/**
 * The preferences file, deliberately, rather than the encrypted store the tokens live in.
 *
 * A verifier is worth nothing on its own: it opens no session, and the code it would be paired with
 * is delivered by Android to this package's verified App Link and nowhere else. It is also gone
 * within ten minutes either way, whereas a refresh token is a 30-day credential — which is exactly
 * why that one is not kept here.
 */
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
