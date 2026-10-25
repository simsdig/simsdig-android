package com.android.feature.auth

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.oauth.OAuthCallbackSource
import com.android.core.common.oauth.OAuthEndpoints
import com.android.core.common.oauth.OAuthRepository
import com.android.core.common.oauth.OAuthTokens
import com.android.core.common.oauth.PendingAuthorization
import com.android.core.common.oauth.PendingAuthorizationStore
import com.android.core.common.oauth.RefreshOutcome
import com.android.core.common.oauth.TokenStore
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.schools.School
import com.android.core.common.schools.SchoolDirectoryRepository
import com.android.core.common.session.SessionIdentity
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertTrue

/**
 * One ordered log of everything a sign-in did, written by the fakes in this file and by [record].
 *
 * Order is what this module's tests are actually about. At the end of a completed sign-in "the
 * school was saved" and "Home was announced" are both true, and so they are at the end of one that
 * saved it *after* navigating — the sequence is the only thing that separates them, and per-fake
 * call counters cannot express it. [assertHappensBefore] reads the log.
 */
typealias Journal = MutableList<String>

fun journal(): Journal = mutableListOf()

fun assertHappensBefore(journal: List<String>, first: String, second: String) {
    val firstAt = journal.indexOf(first)
    val secondAt = journal.indexOf(second)
    assertTrue("\"$first\" never happened — the log reads $journal", firstAt >= 0)
    assertTrue("\"$second\" never happened — the log reads $journal", secondAt >= 0)
    assertTrue(
        "\"$first\" has to come before \"$second\", but the log reads $journal",
        firstAt < secondAt,
    )
}

/**
 * Collects everything a `Channel`-backed effect flow emits from now on, and notes each one in
 * [journal] so its position relative to the session writes can be asserted.
 *
 * The channel is a rendezvous one, so `trySend` drops the effect unless a receiver is already
 * suspended on it — the collector has to be running *before* the intent is called, and it has to be
 * unconfined, or the emission and the assertion never meet.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>, journal: Journal? = null): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        flow.collect {
            items += it
            journal?.add("effect:$it")
        }
    }
    return items
}

fun currentUser() = CurrentUser(
    user = UserInfo(
        id = "user-1",
        name = "Budi Santoso",
        nickname = "Budi",
        email = "budi@sman1samarinda.sch.id",
        image = null,
        emailVerified = true,
        active = true,
        secondaryEmail = null,
        createdAt = null,
        updatedAt = null,
    ),
    profile = UserProfile.General,
    type = UserType.STUDENT,
)

/** What `GET api/users/me/session` answers for a student who may submit letters. */
fun sessionAccess(permissions: List<String> = listOf("submit:letter")) = SessionAccess(
    roles = listOf("Siswa"),
    permissions = permissions,
    isHomeroomTeacher = false,
)

/** A stored pair, expiring an hour out unless a test says otherwise. */
fun oauthTokens(
    accessToken: String = "access-1",
    refreshToken: String = "refresh-1",
    expiresAtMillis: Long = Long.MAX_VALUE,
) = OAuthTokens(accessToken, refreshToken, expiresAtMillis)

/**
 * The session store as the auth ViewModels use it: what was written, in what order, and what a
 * later read gives back.
 */
class RecordingSessionRepository(private val journal: Journal) : SessionRepository {

    var storedToken: String? = null
    var storedBaseUrl: String? = null

    /** Set to make the first read fail the way an unreadable DataStore does. */
    var readFailure: Throwable? = null

    /** Set to make the base-url write fail the way a full or unwritable DataStore does. */
    var saveBaseUrlFailure: Throwable? = null

    val savedIdentities = mutableListOf<SavedIdentity>()
    val savedPermissions = mutableListOf<List<String>>()

    data class SavedIdentity(
        val userId: String?,
        val userName: String?,
        val userEmail: String?,
        val userProfile: String?,
        val userType: String?,
    )

    override suspend fun getToken(): String? {
        readFailure?.let { throw it }
        journal += "getToken"
        return storedToken
    }

    override suspend fun saveIdentity(
        userId: String?,
        userName: String?,
        userEmail: String?,
        userProfile: String?,
        userType: String?,
    ) {
        journal += "saveIdentity"
        savedIdentities += SavedIdentity(userId, userName, userEmail, userProfile, userType)
    }

    override suspend fun clearSession() {
        journal += "clearSession"
        storedToken = null
        // `AuthPreferences.clear` deliberately leaves `school_base_url` behind, which is what lets
        // the picker open on the school this device signed into last (SG-4). A fake that dropped it
        // here would make that behaviour untestable and the next launch look wrong.
    }

    override suspend fun savePermissions(permissions: List<String>) {
        journal += "savePermissions"
        savedPermissions += permissions
    }

    override suspend fun saveRoles(roles: List<String>) {
        journal += "saveRoles"
    }

    override suspend fun saveBaseUrl(url: String) {
        journal += "saveBaseUrl"
        saveBaseUrlFailure?.let { throw it }
        storedBaseUrl = url
    }

    override suspend fun getBaseUrl(): String? {
        journal += "getBaseUrl"
        return storedBaseUrl
    }

    // Nothing in :feature:auth reads these; a call would mean the flow under test changed shape.
    private fun unused(member: String): Nothing =
        throw UnsupportedOperationException("the auth screens never call $member")

    override suspend fun getCachedUserId(): String? = unused("getCachedUserId")
    override suspend fun getCachedUserName(): String? = unused("getCachedUserName")
    override suspend fun getCachedUserEmail(): String? = unused("getCachedUserEmail")
    override fun getUserProfileFlow(): Flow<String?> = unused("getUserProfileFlow")
    override suspend fun getCachedUserType(): String? = unused("getCachedUserType")
    override fun getUserTypeFlow(): Flow<String?> = unused("getUserTypeFlow")
    override fun getSessionIdentityFlow(): Flow<SessionIdentity> = unused("getSessionIdentityFlow")
    override suspend fun saveUserName(name: String) = unused("saveUserName")
    override suspend fun saveUserProfile(profile: String) = unused("saveUserProfile")
    override suspend fun saveUserType(type: String) = unused("saveUserType")
    override suspend fun getPermissions(): List<String> = unused("getPermissions")
    override fun getPermissionsFlow(): Flow<List<String>> = unused("getPermissionsFlow")
    override suspend fun getRoles(): List<String> = unused("getRoles")
    override fun getRolesFlow(): Flow<List<String>> = unused("getRolesFlow")
    override fun hasPermission(permission: String): Flow<Boolean> = unused("hasPermission")
    override fun getAbilityFlow(): Flow<Ability> = unused("getAbilityFlow")
    override suspend fun clearBaseUrl() = unused("clearBaseUrl")
}

/**
 * The tokens at rest, in memory.
 *
 * The real one encrypts under an AndroidKeyStore key that does not exist on the JVM, so the tests
 * exercise everything around it and take the storage itself on trust — see EncryptedTokenStore's
 * own note about what only a device can prove.
 */
class FakeTokenStore(private val journal: Journal) : TokenStore {

    var stored: OAuthTokens? = null

    override suspend fun load(): OAuthTokens? = stored

    override suspend fun save(tokens: OAuthTokens) {
        journal += "saveTokens"
        stored = tokens
    }

    override suspend fun clear() {
        journal += "clearTokens"
        stored = null
    }
}

/**
 * The school's OAuth endpoints and the exchanges that run against them.
 *
 * [endpoints] answers a document by default, because most tests are about what happens once the
 * browser comes back. Set [endpointsAnswer] to make discovery fail — the case where a school has
 * not been upgraded yet, which the picker has to say something about rather than opening a browser
 * at nothing.
 */
class FakeOAuthRepository(private val journal: Journal) : OAuthRepository {

    var endpointsAnswer: () -> Resource<OAuthEndpoints> = {
        Resource.Success(
            OAuthEndpoints(
                issuer = "https://sims.sman1samarinda.sch.id/api/auth",
                authorizationEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/authorize",
                tokenEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/token",
                revocationEndpoint = "https://sims.sman1samarinda.sch.id/api/auth/oauth2/revoke",
            )
        )
    }

    var exchangeAnswer: () -> Resource<OAuthTokens> = { Resource.Success(oauthTokens()) }

    val exchanges = mutableListOf<Pair<String, String>>()
    val revocations = mutableListOf<String>()

    override suspend fun endpoints(baseUrl: String): Resource<OAuthEndpoints> {
        journal += "discover"
        return endpointsAnswer()
    }

    override suspend fun exchangeCode(
        baseUrl: String,
        code: String,
        codeVerifier: String,
    ): Resource<OAuthTokens> {
        journal += "exchangeCode"
        exchanges += code to codeVerifier
        return exchangeAnswer()
    }

    override suspend fun refresh(baseUrl: String, refreshToken: String): RefreshOutcome =
        throw UnsupportedOperationException("the auth screens never refresh")

    override suspend fun revoke(baseUrl: String, refreshToken: String) {
        journal += "revoke"
        revocations += refreshToken
    }
}

/**
 * The link the browser comes back with, on a channel of this test's own.
 *
 * Not the process-wide `OAuthCallbackEvent`: a collector that is never cancelled stays queued on a
 * channel, so one test's ViewModel would go on receiving the next test's callbacks.
 */
class FakeOAuthCallbacks : OAuthCallbackSource {

    private val _links = Channel<String>(Channel.BUFFERED)

    override val links: Flow<String> = _links.receiveAsFlow()

    fun emit(url: String) {
        _links.trySend(url)
    }
}

/**
 * What the browser is holding the other half of, in memory.
 *
 * [expireEverything] stands in for the ten minutes a real one enforces, which is what a browser tab
 * left open overnight runs into.
 */
class FakePendingAuthorizations(private val journal: Journal) : PendingAuthorizationStore {

    var stored: PendingAuthorization? = null

    var expireEverything: Boolean = false

    override suspend fun save(pending: PendingAuthorization) {
        journal += "savePendingAuthorization"
        stored = pending
    }

    override suspend fun load(nowMillis: Long): PendingAuthorization? =
        if (expireEverything) null else stored

    override suspend fun clear() {
        journal += "clearPendingAuthorization"
        stored = null
    }
}

/**
 * A miniature of `FcmPushTokenLifecycle.onSignedIn`, down to the branch that matters here: with no
 * FCM token it returns without sending anything, and from this module that is indistinguishable
 * from a completed registration. Set [hasFcmToken] to false for a handset without Play Services,
 * where `currentFcmToken()` answers null.
 */
class FakePushTokenLifecycle(private val journal: Journal) : PushTokenLifecycle {

    var hasFcmToken: Boolean = true

    var signedInCalls = 0
        private set

    var registrationsSent = 0
        private set

    override suspend fun onSignedIn() {
        signedInCalls++
        journal += "registerPushToken"
        if (!hasFcmToken) return
        registrationsSent++
    }

    override suspend fun onSignedOut() =
        throw UnsupportedOperationException("the auth screens never sign out")
}

/** Backs the identity read the sign-in and splash screens run before Home. */
class FakeUserRepository(private val journal: Journal) : UserRepository {

    var answer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }

    var reads = 0
        private set

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        reads++
        journal += "readCurrentUser"
        return answer()
    }

    var accessAnswer: () -> Resource<SessionAccess> = { Resource.Success(sessionAccess()) }

    override suspend fun getSessionAccess(): Resource<SessionAccess> {
        journal += "readSessionAccess"
        return accessAnswer()
    }

    override suspend fun getUserType(): UserType =
        throw UnsupportedOperationException("the auth screens never read the user type")

    override suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser> =
        throw UnsupportedOperationException("the auth screens never edit the profile")

    override suspend fun uploadImage(imageBytes: ByteArray, filename: String): Resource<UploadImage> =
        throw UnsupportedOperationException("the auth screens never upload an image")

    override fun clearCache() =
        throw UnsupportedOperationException("the auth screens never clear the user cache")
}

/** The browser Vivo ships, which offers no Custom Tabs: what SG-222's phone signed in with. */
const val VIVO_BROWSER = "com.vivo.browser"

/** Two browsers that do offer Custom Tabs, for the sign-in browser choice. */
const val FIREFOX = "org.mozilla.firefox"
const val SAMSUNG_INTERNET = "com.sec.android.app.sbrowser"

/** What a web link resolves to when no default browser is set: the system chooser, in `android`. */
const val SYSTEM_CHOOSER = "android"

/** One school as the central host lists it, base URL already normalised by the repository. */
fun directorySchool(
    npsn: String = "30401066",
    name: String = "SMAN 1 Samarinda",
    baseUrl: String = "https://sims.sman1samarinda.sch.id/",
    logoUrl: String? = "https://simsdig.janjianaja.net/logos/30401066.png",
) = School(npsn = npsn, name = name, baseUrl = baseUrl, logoUrl = logoUrl)

/**
 * The school list the picker reads at start (SG-4).
 *
 * It answers the one live school by default, because that is what the central host holds today and
 * most tests are about what happens after the list arrives. [answer] replaces it — with a failure,
 * or with an empty list — and [calls] is what the development flavor asserts stays at zero: that
 * build must not even ask for a list it is not allowed to sign into (AND-130).
 */
class FakeSchoolDirectoryRepository(private val journal: Journal) : SchoolDirectoryRepository {

    var answer: () -> Resource<List<School>> = { Resource.Success(listOf(directorySchool())) }

    var calls = 0
        private set

    override suspend fun getSchools(): Resource<List<School>> {
        calls++
        journal += "getSchools"
        return answer()
    }
}
