package com.android.feature.cbt.data.local

import com.android.feature.cbt.FakePreferencesStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The id the server binds an attempt to. A disk failure must come back as null rather than throw,
 * because both callers run it in a bare `viewModelScope.launch` (SG-334).
 */
class CbtDevicePreferencesTest {

    private val store = FakePreferencesStore()
    private val preferences = CbtDevicePreferences(store)

    @Test
    fun `the first start saves an id and every later start reads the same one`() = runTest {
        val first = preferences.getOrCreateDeviceId()
        val second = preferences.getOrCreateDeviceId()

        assertNotNull(first)
        assertEquals(first, second)
        assertEquals("only the first start writes", 1, store.writes)
    }

    @Test
    fun `an id that cannot be saved is not handed out`() = runTest {
        store.failWrites = true

        assertNull(preferences.getOrCreateDeviceId())
    }

    @Test
    fun `a file that cannot be read gives no id instead of throwing`() = runTest {
        store.failReads = true

        assertNull(preferences.getOrCreateDeviceId())
        assertEquals(0, store.writes)
    }

    @Test
    fun `a saved id is still read once the disk is full`() = runTest {
        val saved = preferences.getOrCreateDeviceId()
        store.failWrites = true

        assertEquals(saved, preferences.getOrCreateDeviceId())
    }
}
