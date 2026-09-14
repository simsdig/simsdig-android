package com.android.core.common.session

import app.cash.turbine.test
import com.android.core.common.AuthTokenProvider
import com.android.core.common.SchoolProvider
import com.android.core.common.access.Access
import com.android.core.common.cache.SessionScopedValue
import com.android.core.common.oauth.OAuthTokens
import com.android.core.common.oauth.TokenStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * DataStore is only half of where a session lives. The credential itself is in the encrypted token
 * store since SG-4, and [AuthTokenProvider] — the process-wide `object` `currentSessionScope()`
 * keys every [SessionScopedValue] on — has to be emptied with it. A sign-out that reached only
 * DataStore would leave every session-scoped cache serving the previous account's data.
 *
 * [SessionScopedCacheTest] pins the cache; this pins the thing that invalidates it.
 */
class SessionRepositoryImplTest {

    private val authPreferences = mockk<AuthPreferences>(relaxed = true)
    private val tokenStore = mockk<TokenStore>(relaxed = true)
    private val connectionPool = mockk<ConnectionPool>(relaxed = true)
    private val okHttpClient = mockk<OkHttpClient>()
    private val repository = SessionRepositoryImpl(authPreferences, tokenStore, okHttpClient)

    @Before
    fun stubConnectionPool() {
        every { okHttpClient.connectionPool } returns connectionPool
    }

    /** Both providers are process-wide singletons; a value left behind leaks into the next test. */
    @Before
    @After
    fun resetProviders() {
        AuthTokenProvider.setToken(null)
        SchoolProvider.setCurrentBaseUrl(null)
    }

    // region the credential

    /**
     * The one place the app answers "is anybody signed in": the encrypted store. Preferences no
     * longer has a token to read — `AuthPreferences` lost that accessor with SG-4, so a build that
     * tried to accept the old `session_token` row would not compile — and this pins the store it
     * reads instead.
     */
    @Test
    fun `the credential is read from the encrypted store`() = runTest {
        coEvery { tokenStore.load() } returns OAuthTokens("access-123", "refresh-123", 0L)

        assertEquals("access-123", repository.getToken())
        coVerify(exactly = 1) { tokenStore.load() }
    }

    @Test
    fun `no stored pair means nobody is signed in`() = runTest {
        coEvery { tokenStore.load() } returns null

        assertNull(repository.getToken())
    }

    @Test
    fun `saving an identity writes no token anywhere`() = runTest {
        repository.saveIdentity(
            userId = "u1",
            userName = "Budi",
            userEmail = "budi@sman1samarinda.sch.id",
            userProfile = "core/avatars/u1.jpg",
            userType = "TEACHER",
        )

        coVerify(exactly = 1) {
            authPreferences.saveIdentity(
                userId = "u1",
                userName = "Budi",
                userEmail = "budi@sman1samarinda.sch.id",
                userProfile = "core/avatars/u1.jpg",
                userType = "TEACHER",
            )
        }
        assertNull(AuthTokenProvider.getToken())
        coVerify(exactly = 0) { tokenStore.save(any()) }
    }

    // endregion

    // region clearSession

    @Test
    fun `clearSession drops the tokens, the provider and the store, and evicts the pool`() = runTest {
        AuthTokenProvider.setToken("bearer-123")

        repository.clearSession()

        assertNull(AuthTokenProvider.getToken())
        // The refresh token above all: left behind, it would keep minting access tokens for an
        // account this device has just forgotten.
        coVerify(exactly = 1) { tokenStore.clear() }
        coVerify(exactly = 1) { authPreferences.clear() }
        verify(exactly = 1) { connectionPool.evictAll() }
    }

    /**
     * The reason the token has to be nulled rather than merely removed from disk: every
     * [SessionScopedValue] in the app keys its entries on
     * `"${SchoolProvider.getCurrentBaseUrl()}|${AuthTokenProvider.getToken()}"`, so signing out is
     * what makes a profile cached under the teacher account read back as a miss for the student who
     * signs in next — inside the same process, with the same repository singletons.
     */
    @Test
    fun `a value cached before clearSession reads back as a miss after it`() = runTest {
        SchoolProvider.setCurrentBaseUrl("https://sims.sman1samarinda.sch.id/")
        AuthTokenProvider.setToken("token-guru")
        val cached = SessionScopedValue<String>(ttlMillis = 5 * 60 * 1000L)
        cached.put("profil guru")
        assertEquals("profil guru", cached.get())

        repository.clearSession()

        assertNull(cached.get())
    }

    // endregion

    // region permissions

    @Test
    fun `a manage-all holder passes every permission check, whatever is asked`() = runTest {
        every { authPreferences.getPermissionsFlow() } returns flowOf(listOf("manage:all"))

        listOf("read:letter", "take:exam", "manage:course", "anything:at:all").forEach { permission ->
            repository.hasPermission(permission).test {
                assertTrue(permission, awaitItem())
                awaitComplete()
            }
        }
    }

    @Test
    fun `an ordinary holder passes only the grant it actually has`() = runTest {
        every { authPreferences.getPermissionsFlow() } returns flowOf(listOf("read:letter"))

        repository.hasPermission("read:letter").test {
            assertTrue(awaitItem())
            awaitComplete()
        }
        repository.hasPermission("manage:letter").test {
            assertFalse(awaitItem())
            awaitComplete()
        }
    }

    /**
     * `hasPermission` is a literal membership test; the CASL wildcards live in [com.android.core.common.access.Ability],
     * which `getAbilityFlow` maps the same list through. A screen gated on `can(...)` therefore sees
     * `manage:course` as granting `access:course` while `hasPermission("access:course")` does not.
     */
    @Test
    fun `getAbilityFlow resolves the wildcards that hasPermission does not`() = runTest {
        every { authPreferences.getPermissionsFlow() } returns flowOf(listOf("manage:course"))

        repository.getAbilityFlow().test {
            val ability = awaitItem()
            assertTrue(ability.can("read", "course"))
            assertTrue(ability.can(Access("access", "course")))
            awaitComplete()
        }

        repository.hasPermission("access:course").test {
            assertFalse(awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `an empty permission list produces an ability that grants nothing`() = runTest {
        every { authPreferences.getPermissionsFlow() } returns flowOf(emptyList())

        repository.getAbilityFlow().test {
            val ability = awaitItem()
            assertTrue(ability.isEmpty)
            assertFalse(ability.can("read", "letter"))
            awaitComplete()
        }
    }

    /** The permission list changes mid-session on a re-fetch; the gate has to follow it. */
    @Test
    fun `hasPermission follows the permission list when it changes`() = runTest {
        val permissions = MutableStateFlow(emptyList<String>())
        every { authPreferences.getPermissionsFlow() } returns permissions

        repository.hasPermission("read:letter").test {
            assertFalse(awaitItem())

            permissions.value = listOf("read:letter")

            assertTrue(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // endregion

    // region the pass-throughs

    @Test
    fun `the cached identity is read straight back off the store`() = runTest {
        coEvery { tokenStore.load() } returns OAuthTokens("bearer-123", "refresh-123", 0L)
        coEvery { authPreferences.getUserId() } returns "u1"
        coEvery { authPreferences.getUserName() } returns "Budi"
        coEvery { authPreferences.getUserEmail() } returns "budi@sman1samarinda.sch.id"
        coEvery { authPreferences.getUserType() } returns "TEACHER"
        coEvery { authPreferences.getBaseUrl() } returns "https://sims.sman1samarinda.sch.id/"
        coEvery { authPreferences.getPermissions() } returns listOf("manage:all")
        coEvery { authPreferences.getRoles() } returns listOf("admin")

        assertEquals("bearer-123", repository.getToken())
        assertEquals("u1", repository.getCachedUserId())
        assertEquals("Budi", repository.getCachedUserName())
        assertEquals("budi@sman1samarinda.sch.id", repository.getCachedUserEmail())
        assertEquals("TEACHER", repository.getCachedUserType())
        assertEquals("https://sims.sman1samarinda.sch.id/", repository.getBaseUrl())
        assertEquals(listOf("manage:all"), repository.getPermissions())
        assertEquals(listOf("admin"), repository.getRoles())
    }

    @Test
    fun `the writers reach the store, and none of them touches the token provider`() = runTest {
        repository.saveUserName("Budi")
        repository.saveUserProfile("core/avatars/u1.jpg")
        repository.saveUserType("STAFF")
        repository.savePermissions(listOf("read:letter"))
        repository.saveRoles(listOf("teacher"))
        repository.saveBaseUrl("https://sims.sman1samarinda.sch.id/")
        repository.clearBaseUrl()

        coVerify(exactly = 1) { authPreferences.saveUserName("Budi") }
        coVerify(exactly = 1) { authPreferences.saveUserProfile("core/avatars/u1.jpg") }
        coVerify(exactly = 1) { authPreferences.saveUserType("STAFF") }
        coVerify(exactly = 1) { authPreferences.savePermissions(listOf("read:letter")) }
        coVerify(exactly = 1) { authPreferences.saveRoles(listOf("teacher")) }
        coVerify(exactly = 1) { authPreferences.saveBaseUrl("https://sims.sman1samarinda.sch.id/") }
        coVerify(exactly = 1) { authPreferences.clearBaseUrl() }
        assertNull(AuthTokenProvider.getToken())
    }

    @Test
    fun `the observed identity flows come straight off the store`() = runTest {
        every { authPreferences.getUserProfileFlow() } returns flowOf("core/avatars/u1.jpg")
        every { authPreferences.getUserTypeFlow() } returns flowOf("TEACHER")
        every { authPreferences.getRolesFlow() } returns flowOf(listOf("admin"))
        every { authPreferences.getPermissionsFlow() } returns flowOf(listOf("manage:all"))

        repository.getUserProfileFlow().test {
            assertEquals("core/avatars/u1.jpg", awaitItem())
            awaitComplete()
        }
        repository.getUserTypeFlow().test {
            assertEquals("TEACHER", awaitItem())
            awaitComplete()
        }
        repository.getRolesFlow().test {
            assertEquals(listOf("admin"), awaitItem())
            awaitComplete()
        }
        repository.getPermissionsFlow().test {
            assertEquals(listOf("manage:all"), awaitItem())
            awaitComplete()
        }
    }

    // endregion
}
