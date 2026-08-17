package com.android.feature.auth

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.AuthRepository
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SocialAuthRepository
import com.android.core.common.session.model.Session
import com.android.core.common.session.model.SessionResp
import com.android.core.common.session.model.UserAuth
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertTrue

/**
 * One ordered log of everything a sign-in did, written by the fakes in this file and by [record].
 *
 * Order is what this module's tests are actually about. At the end of a completed sign-in "the
 * session was saved" and "Home was announced" are both true, and so they are at the end of one that
 * saved the session *after* navigating — the sequence is the only thing that separates them, and
 * per-fake call counters cannot express it. [assertHappensBefore] reads the log.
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

/** A session the way `GET api/auth/get-session` hands it over, nullable holes and all. */
fun sessionResp(
    id: String? = "user-1",
    name: String? = "Budi Santoso",
    email: String? = "budi@sman1samarinda.sch.id",
    image: String? = "uploads/budi.jpg",
    // Core has sent a null inside these arrays before, which is why the ViewModels filterNotNull.
    permissions: List<String?>? = listOf("access:course", null, "read:schedule"),
    roles: List<String?>? = listOf("STUDENT", null),
) = SessionResp(
    session = Session(
        ipAddress = null,
        userAgent = null,
        id = "ses-1",
        userId = id,
        expiresAt = null,
        token = "session-row-token",
    ),
    user = UserAuth(
        emailVerified = true,
        image = image,
        secondaryEmail = null,
        permissions = permissions,
        roles = roles,
        name = name,
        active = true,
        id = id,
        email = email,
    ),
)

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

/**
 * The session store as the auth ViewModels use it: what was written, in what order, and what a
 * later read gives back.
 */
class RecordingSessionRepository(private val journal: Journal) : SessionRepository {

    var storedToken: String? = null
    var storedBaseUrl: String? = null

    /** Set to make the first read fail the way an unreadable DataStore does. */
    var readFailure: Throwable? = null

    /** Set to make the session write fail the way a full or unwritable DataStore does. */
    var saveSessionFailure: Throwable? = null

    val savedSessions = mutableListOf<SavedSession>()
    val savedPermissions = mutableListOf<List<String>>()
    val savedRoles = mutableListOf<List<String>>()

    data class SavedSession(
        val token: String,
        val userId: String?,
        val userName: String?,
        val userEmail: String?,
        val userProfile: String?,
    )

    override suspend fun getToken(): String? {
        readFailure?.let { throw it }
        journal += "getToken"
        return storedToken
    }

    override suspend fun saveToken(token: String) {
        journal += "saveToken"
        storedToken = token
    }

    override suspend fun saveSession(
        token: String,
        sessionData: String?,
        userId: String?,
        userName: String?,
        userEmail: String?,
        userProfile: String?,
        userType: String?,
    ) {
        journal += "saveSession"
        saveSessionFailure?.let { throw it }
        savedSessions += SavedSession(token, userId, userName, userEmail, userProfile)
        storedToken = token
    }

    override suspend fun clearSession() {
        journal += "clearSession"
        storedToken = null
        storedBaseUrl = null
    }

    override suspend fun savePermissions(permissions: List<String>) {
        journal += "savePermissions"
        savedPermissions += permissions
    }

    override suspend fun saveRoles(roles: List<String>) {
        journal += "saveRoles"
        savedRoles += roles
    }

    override suspend fun saveBaseUrl(url: String) {
        journal += "saveBaseUrl"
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

/** Answers `getSession` from a queue, so the retry loop can be handed a failure then a success. */
class FakeAuthRepository(private val journal: Journal) : AuthRepository {

    private val queued = ArrayDeque<Resource<SessionResp>>()

    var calls = 0
        private set

    /**
     * Set to make the fetch throw instead of answering. A `CancellationException` here is what the
     * ViewModel really sees when the screen is left while the request is still out.
     */
    var failure: Throwable? = null

    fun enqueue(vararg answers: Resource<SessionResp>) = answers.forEach { queued.addLast(it) }

    override suspend fun getSession(): Resource<SessionResp> {
        calls++
        journal += "getSession"
        failure?.let { throw it }
        return queued.removeFirstOrNull() ?: Resource.Error("nothing enqueued for call $calls")
    }

    override suspend fun signOut(success: Boolean): Resource<Boolean> =
        throw UnsupportedOperationException("the auth screens never sign out")
}

class FakeSocialAuthRepository(private val journal: Journal) : SocialAuthRepository {

    var answer: () -> Resource<String> = { Resource.Success("bearer-from-google") }

    val idTokens = mutableListOf<String>()

    override suspend fun signInWithGoogle(idToken: String): Resource<String> {
        journal += "exchangeGoogleIdToken"
        idTokens += idToken
        return answer()
    }
}

/**
 * A miniature of `FcmPushTokenLifecycle.onSignedIn`, down to the branch that matters here: with no
 * FCM token it returns without sending anything, and from this module that is indistinguishable
 * from a completed registration. Set [hasFcmToken] to false to get the development flavor, where
 * Firebase is off on purpose and `currentFcmToken()` is always null.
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

/** Backs the eager current-user prefetch the login and splash screens run before Home. */
class FakeUserRepository(private val journal: Journal) : UserRepository {

    var answer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }

    var reads = 0
        private set

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        reads++
        journal += "prefetchCurrentUser"
        return answer()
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
