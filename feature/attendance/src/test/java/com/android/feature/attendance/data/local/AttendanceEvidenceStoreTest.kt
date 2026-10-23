package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.feature.attendance.util.AttendancePhotoFileStore
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The store owns the photo files it points at, so a date it fails to match is not a display bug —
 * it deletes the only copy of a selfie that was just sent. These cover the mismatch that did exactly
 * that: the record's `date` is a Prisma `DateTime @db.Date` and arrives as a UTC midnight timestamp,
 * while every date the app hands in is a plain `yyyy-MM-dd`.
 */
class AttendanceEvidenceStoreTest {

    private val photoFileStore = mockk<AttendancePhotoFileStore>(relaxed = true)
    private val preferences = InMemoryPreferences()
    private val store = AttendanceEvidenceStore(preferences, photoFileStore) { "user-1" }

    @Test
    fun `evidence filed under a raw server timestamp is not pruned as another day`() = runTest {
        store.save(evidence(date = "2026-07-31T00:00:00.000Z", photoFilePath = "/photos/today.jpg"))

        store.pruneOtherDates("2026-07-31")

        assertEquals(1, store.getForDate("2026-07-31").size)
        verify(exactly = 0) { photoFileStore.delete("/photos/today.jpg") }
    }

    @Test
    fun `yesterday's evidence is still pruned and its photo deleted`() = runTest {
        store.save(evidence(date = "2026-07-30", photoFilePath = "/photos/yesterday.jpg"))

        store.pruneOtherDates("2026-07-31")

        assertEquals(0, store.getForDate("2026-07-30").size)
        verify { photoFileStore.delete("/photos/yesterday.jpg") }
    }

    @Test
    fun `a re-punch supersedes the earlier entry even when the two dates are spelled differently`() = runTest {
        store.save(evidence(date = "2026-07-31T00:00:00.000Z", photoFilePath = "/photos/first.jpg"))
        store.save(evidence(date = "2026-07-31", photoFilePath = "/photos/second.jpg"))

        val kept = store.getForDate("2026-07-31")

        assertEquals(1, kept.size)
        assertEquals("/photos/second.jpg", kept.single().photoFilePath)
        verify { photoFileStore.delete("/photos/first.jpg") }
    }

    @Test
    fun `a punch saves over a row written under renamed keys instead of crashing`() = runTest {
        preferences.seed("punch_evidence_user-1", PRE_SG_163_ROW)

        store.save(evidence(date = "2026-07-31", photoFilePath = "/photos/today.jpg"))

        assertEquals(listOf("/photos/today.jpg"), store.getForDate("2026-07-31").map { it.photoFilePath })
    }

    @Test
    fun `a row written under renamed keys is neither shown nor in the way of pruning`() = runTest {
        preferences.seed("punch_evidence_user-1", PRE_SG_163_ROW)

        store.pruneOtherDates("2026-07-31")

        assertEquals(emptyList<AttendancePunchEvidence>(), store.getForDate("2026-07-31"))
        assertEquals(emptyList<AttendancePunchEvidence>(), store.getAllForEveryUser())
    }

    private fun evidence(date: String, photoFilePath: String) = AttendancePunchEvidence(
        date = date,
        slotId = "slot-1",
        isCheckIn = true,
        photoFilePath = photoFilePath,
        note = null,
        recordedAtEpochMillis = 0L
    )

    private companion object {
        /** What a minified build before SG-163 saved: R8 had renamed every field to a letter. */
        const val PRE_SG_163_ROW = """[{"a":"2026-07-30","b":"slot-1","c":true,"d":"/photos/old.jpg","e":null,"f":0}]"""
    }

    /**
     * Stands in for the real preferences file. DataStore writes by renaming a `.tmp` over the
     * target, which Windows refuses while the previous file is still open — so a file-backed store
     * fails on the second write here for reasons that have nothing to do with what is under test.
     */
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
