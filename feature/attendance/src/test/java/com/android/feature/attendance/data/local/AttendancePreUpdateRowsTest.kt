package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.feature.attendance.util.AttendancePhotoFileStore
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A build before SG-163 saved the queue and the refusals under the names R8 had given their fields.
 * Read back now, such a row has `null` in its id and slot, which stopped the worker on every run
 * and crashed the refusal dialog's OK (SG-298). These pin that such a row is skipped, and that a
 * readable row saved beside it still comes through.
 */
class AttendancePreUpdateRowsTest {

    private val preferences = InMemoryPreferences()
    private val photoFileStore = mockk<AttendancePhotoFileStore>(relaxed = true)

    private val queue = AttendanceOfflineQueueStore(preferences) { "user-1" }
    private val failures = AttendanceFailedPunchStore(preferences, photoFileStore) { "user-1" }

    @Test
    fun `a queued punch saved under renamed keys is skipped and the one behind it still replays`() = runTest {
        preferences.seed("pending_punches_user-1", "[$PRE_SG_163_ROW,$READABLE_ROW]")

        assertEquals(listOf("punch-today"), queue.getAll().map { it.clientRequestId })
    }

    @Test
    fun `a refusal saved under renamed keys is never shown`() = runTest {
        preferences.seed("failed_punches_user-1", "[$PRE_SG_163_ROW]")

        assertEquals(emptyList<AttendanceFailedPunch>(), failures.getAll())
    }

    @Test
    fun `a refusal saved under renamed keys does not hide one saved beside it`() = runTest {
        preferences.seed("failed_punches_user-1", "[$PRE_SG_163_ROW,$READABLE_ROW]")

        assertEquals(listOf("punch-today"), failures.getAll().map { it.clientRequestId })
    }

    @Test
    fun `a blob that is not a list at all still reads as empty`() = runTest {
        preferences.seed("pending_punches_user-1", "not json")

        assertEquals(emptyList<AttendancePendingPunch>(), queue.getAll())
    }

    private companion object {
        /** Every field renamed to a letter, the way a minified build before SG-163 wrote it. */
        const val PRE_SG_163_ROW = """{"a":"punch-old","b":"slot-1","c":true,"d":0}"""
        const val READABLE_ROW = """{"clientRequestId":"punch-today","slotId":"slot-1","isCheckIn":true}"""
    }

    /** Stands in for the real preferences file; see [AttendanceEvidenceStoreTest] for why. */
    private class InMemoryPreferences : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        private val mutex = Mutex()

        override val data: Flow<Preferences> = state

        fun seed(key: String, value: String) {
            state.value = state.value.toMutablePreferences().apply { set(stringPreferencesKey(key), value) }
        }

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            mutex.withLock { transform(state.value).also { state.value = it } }
    }
}
