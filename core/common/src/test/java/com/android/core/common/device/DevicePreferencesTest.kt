package com.android.core.common.device

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

/**
 * The id the server binds an attempt to. A disk failure must come back as null rather than throw,
 * because the exam callers run it in a bare `viewModelScope.launch` (SG-334).
 */
class DevicePreferencesTest {

    private val store = FakePreferencesStore()
    private val preferences = DevicePreferences(store)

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

        assertNull(DevicePreferences(broken).getOrCreateDeviceId())
    }

    @Test
    fun `a saved id is still read once the disk is full`() = runTest {
        val saved = preferences.getOrCreateDeviceId()
        store.failWrites = true

        assertEquals(saved, preferences.getOrCreateDeviceId())
    }

    /** An update that read another key would mint a new id and lock students out of bound attempts (SG-731). */
    @Test
    fun `the id an older build saved for exams is the one handed out`() = runTest {
        store.edit { it[stringPreferencesKey("cbt_device_id")] = "saved-by-2-9-0" }

        assertEquals("saved-by-2-9-0", preferences.getOrCreateDeviceId())
    }
}

/**
 * A `DataStore<Preferences>` held in memory, with the two disk failures DataStore surfaces as
 * `IOException`: a file it cannot read (corrupt) and one it cannot write (a full disk).
 */
private class FakePreferencesStore(
    var failReads: Boolean = false,
    var failWrites: Boolean = false,
) : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())

    var writes = 0
        private set

    override val data: Flow<Preferences> = flow {
        if (failReads) throw IOException("Unable to read the preferences file")
        // Taken before the suspension, so two first starts can both read the file without an id.
        val snapshot = state.value
        yield()
        emit(snapshot)
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        if (failWrites) throw IOException("No space left on device")
        writes++
        return transform(state.value).also { state.value = it }
    }
}
