package com.android.feature.cbt.data.local

import com.android.feature.cbt.FakePreferencesStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.android.feature.cbt.silenceAndroidLog
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * The id the server binds an attempt to. A disk failure must come back as null rather than throw,
 * because both callers run it in a bare `viewModelScope.launch` (SG-334).
 */
class CbtDevicePreferencesTest {

    private val store = FakePreferencesStore()
    private val preferences = CbtDevicePreferences(store)

    @Before
    fun setUp() = silenceAndroidLog()

    @Test
    fun `the first start saves an id and every later start reads the same one`() = runTest {
        val first = preferences.getOrCreateDeviceId()
        val second = preferences.getOrCreateDeviceId()

        assertNotNull(first)
        assertEquals(first, second)
        assertEquals("only the first start writes", 1, store.writes)
    }

    @Test
    fun `two first starts at once both get the id that was stored`() = runTest {
        val first = async { preferences.getOrCreateDeviceId() }
        val second = async { preferences.getOrCreateDeviceId() }

        assertNotNull(first.await())
        assertEquals(first.await(), second.await())
        assertEquals(first.await(), preferences.getOrCreateDeviceId())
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
    fun `a failure that is not an IOException gives no id instead of throwing either`() = runTest {
        val broken = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IllegalStateException("two active DataStores") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                throw IllegalStateException("two active DataStores")
        }

        assertNull(CbtDevicePreferences(broken).getOrCreateDeviceId())
    }

    @Test
    fun `a saved id is still read once the disk is full`() = runTest {
        val saved = preferences.getOrCreateDeviceId()
        store.failWrites = true

        assertEquals(saved, preferences.getOrCreateDeviceId())
    }
}
