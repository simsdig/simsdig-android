package com.android.core.common.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.cash.turbine.test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The session half of the app persists here, and the part worth pinning is what [AuthPreferences.clear]
 * deliberately does *not* remove.
 *
 * `school_base_url` outlives the session because the next sign-in has to reach the same school;
 * `theme_mode` because a dark-mode reader signing out does not expect a white flash; and
 * `whats_new_seen_version` because `HomeViewModel.checkWhatsNew()` reads a null there as *fresh
 * install* (#AND-145) — a `clear()` that took it out would replay the release notes after every
 * sign-out.
 *
 * No Robolectric: [FakePreferencesDataStore] is a `DataStore<Preferences>` over a `MutableStateFlow`,
 * which is all that `dataStore.edit { }` and `dataStore.data.first()` actually need.
 */
class AuthPreferencesTest {

    private val store = FakePreferencesDataStore()
    private val preferences = AuthPreferences(store)

    private suspend fun storedKeys(): Set<String> =
        store.data.first().asMap().keys.map { it.name }.toSet()

    // region clear()

    @Test
    fun `clear removes every session key`() = runTest {
        preferences.saveSession(
            token = "tok",
            sessionData = "{}",
            userId = "u1",
            userName = "Budi",
            userEmail = "budi@sman1samarinda.sch.id",
            userProfile = "core/avatars/u1.jpg",
            userType = "TEACHER",
        )
        preferences.savePermissions(listOf("manage:all"))
        preferences.saveRoles(listOf("admin"))

        preferences.clear()

        assertNull(preferences.getToken())
        assertNull(preferences.getSessionData())
        assertNull(preferences.getUserId())
        assertNull(preferences.getUserName())
        assertNull(preferences.getUserEmail())
        assertNull(preferences.getUserProfile())
        assertNull(preferences.getUserType())
        assertEquals(emptyList<String>(), preferences.getPermissions())
        assertEquals(emptyList<String>(), preferences.getRoles())
    }

    @Test
    fun `clear leaves the school, the theme and the what's-new marker in place`() = runTest {
        preferences.saveSession(token = "tok", userId = "u1", userType = "TEACHER")
        preferences.saveBaseUrl("https://sims.sman1samarinda.sch.id/")
        preferences.saveThemeMode("DARK")
        preferences.saveWhatsNewSeenVersion(171)

        preferences.clear()

        assertEquals("https://sims.sman1samarinda.sch.id/", preferences.getBaseUrl())
        assertEquals("DARK", preferences.getThemeModeFlow().first())
        assertEquals(171, preferences.getWhatsNewSeenVersion())
        assertEquals(
            setOf("school_base_url", "theme_mode", "whats_new_seen_version"),
            storedKeys(),
        )
    }

    /**
     * The school URL has its own eraser, used when the reader picks a different school rather than
     * when they sign out — otherwise the next sign-in would post credentials at the old host.
     */
    @Test
    fun `clearBaseUrl is separate from clear and touches nothing else`() = runTest {
        preferences.saveSession(token = "tok")
        preferences.saveBaseUrl("https://staging-sims.sman1samarinda.sch.id/")

        preferences.clearBaseUrl()

        assertNull(preferences.getBaseUrl())
        assertEquals("tok", preferences.getToken())
    }

    // endregion

    // region saveSession

    @Test
    fun `saveSession writes only the optionals it was given`() = runTest {
        preferences.saveSession(token = "tok", userId = "u1", userType = "STUDENT")

        assertEquals("tok", preferences.getToken())
        assertEquals("u1", preferences.getUserId())
        assertEquals("STUDENT", preferences.getUserType())
        assertNull(preferences.getUserName())
        assertNull(preferences.getUserEmail())
        assertNull(preferences.getUserProfile())
        assertNull(preferences.getSessionData())
        assertEquals(setOf("session_token", "user_id", "user_type"), storedKeys())
    }

    /**
     * A null optional leaves what was already there alone rather than blanking it, so a re-signin
     * that reports fewer fields does not wipe the avatar off the home screen.
     */
    @Test
    fun `a null optional does not erase a value written earlier`() = runTest {
        preferences.saveUserProfile("core/avatars/u1.jpg")

        preferences.saveSession(token = "tok-2", userProfile = null)

        assertEquals("core/avatars/u1.jpg", preferences.getUserProfile())
        assertEquals("tok-2", preferences.getToken())
    }

    // endregion

    // region permissions and roles

    @Test
    fun `permissions round-trip through the comma-joined string`() = runTest {
        preferences.savePermissions(listOf("manage:all", "read:letter", "submit:coursework"))

        assertEquals(listOf("manage:all", "read:letter", "submit:coursework"), preferences.getPermissions())
    }

    @Test
    fun `an absent or blank permission string reads as no permissions, never as one empty grant`() = runTest {
        assertEquals(emptyList<String>(), preferences.getPermissions())

        preferences.savePermissions(emptyList())

        assertEquals(emptyList<String>(), preferences.getPermissions())
        assertEquals(emptyList<String>(), preferences.getPermissionsFlow().first())
    }

    @Test
    fun `roles round-trip the same way, and an absent value is no roles`() = runTest {
        assertEquals(emptyList<String>(), preferences.getRoles())

        preferences.saveRoles(listOf("admin", "teacher"))

        assertEquals(listOf("admin", "teacher"), preferences.getRoles())
        assertEquals(listOf("admin", "teacher"), preferences.getRolesFlow().first())

        preferences.saveRoles(emptyList())

        assertEquals(emptyList<String>(), preferences.getRoles())
        assertEquals(emptyList<String>(), preferences.getRolesFlow().first())
    }

    // endregion

    // region isLoggedIn

    /**
     * An empty token is not a session. The distinction matters because a failed refresh used to
     * write `""` rather than removing the key, which left the app "signed in" with nothing to send.
     */
    @Test
    fun `isLoggedIn is false for an absent token and for an empty one`() = runTest {
        assertFalse(preferences.isLoggedIn())

        preferences.saveToken("")

        assertFalse(preferences.isLoggedIn())

        preferences.saveToken("tok")

        assertTrue(preferences.isLoggedIn())

        preferences.clear()

        assertFalse(preferences.isLoggedIn())
    }

    // endregion

    // region what's-new marker

    /**
     * Null is the fresh-install signal, so the very first launch shows no release notes at all.
     */
    @Test
    fun `getWhatsNewSeenVersion is null until something is written`() = runTest {
        assertNull(preferences.getWhatsNewSeenVersion())

        preferences.saveWhatsNewSeenVersion(171)

        assertEquals(171, preferences.getWhatsNewSeenVersion())

        preferences.saveWhatsNewSeenVersion(172)

        assertEquals(172, preferences.getWhatsNewSeenVersion())
    }

    // endregion

    // region the observed values

    /**
     * The avatar is written by the upload on one screen and read by the header on another, so a
     * one-shot read only lands by luck of the timing. These are the flows that keep the screens in
     * step.
     */
    @Test
    fun `the profile flow re-emits when the upload finishes behind the screen showing it`() = runTest {
        preferences.getUserProfileFlow().test {
            assertNull(awaitItem())

            preferences.saveUserProfile("core/avatars/u1.jpg")

            assertEquals("core/avatars/u1.jpg", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the token, type and permission flows follow the writes behind them`() = runTest {
        preferences.getTokenFlow().test {
            assertNull(awaitItem())
            preferences.saveToken("tok")
            assertEquals("tok", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        preferences.getUserTypeFlow().test {
            assertNull(awaitItem())
            preferences.saveUserType("STAFF")
            assertEquals("STAFF", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        preferences.getPermissionsFlow().test {
            assertEquals(emptyList<String>(), awaitItem())
            preferences.savePermissions(listOf("manage:all"))
            assertEquals(listOf("manage:all"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // endregion

    @Test
    fun `the single-value writers are readable one by one`() = runTest {
        preferences.saveSessionData("""{"token":"tok"}""")
        preferences.saveUserId("u1")
        preferences.saveUserName("Budi")
        preferences.saveUserEmail("budi@sman1samarinda.sch.id")
        preferences.saveUserType("TEACHER")

        assertEquals("""{"token":"tok"}""", preferences.getSessionData())
        assertEquals("u1", preferences.getUserId())
        assertEquals("Budi", preferences.getUserName())
        assertEquals("budi@sman1samarinda.sch.id", preferences.getUserEmail())
        assertEquals("TEACHER", preferences.getUserType())
    }
}

/**
 * The smallest thing that is genuinely a `DataStore<Preferences>`: `edit { }` is `updateData { }`
 * with the transform applied to a mutable copy, and `data` is a hot flow of whatever was written
 * last — which is what makes both the suspending readers and the observed flows behave.
 */
private class FakePreferencesDataStore(
    initial: Preferences = emptyPreferences(),
) : DataStore<Preferences> {

    private val state = MutableStateFlow(initial)

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val updated = transform(state.value)
        state.value = updated
        return updated
    }
}
