package com.android.feature.attendance.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A queued punch replays under whatever session the worker finds, and the evidence and failure
 * records are read back as "what you sent today" — so on a device two people sign into, sharing one
 * key recorded one account's attendance against the other's. These pin the isolation, and the
 * one-time inheritance of what earlier builds left under the shared key.
 */
class AttendanceStoreUserScopeTest {

    private val preferences = InMemoryPreferences()
    private var userId: String? = "guru-1"
    private val photoFileStore = mockk<AttendancePhotoFileStore>(relaxed = true)

    private val queue = AttendanceOfflineQueueStore(preferences) { userId }
    private val failures = AttendanceFailedPunchStore(preferences, photoFileStore) { userId }
    private val evidence = AttendanceEvidenceStore(preferences, photoFileStore) { userId }

    @Test
    fun `a punch queued by one account is not replayed by the next`() = runTest {
        queue.add(pendingPunch("punch-guru"))

        userId = "siswa-1"

        assertTrue(queue.getAll().isEmpty())
    }

    @Test
    fun `and is still there when its own account signs back in`() = runTest {
        queue.add(pendingPunch("punch-guru"))

        userId = "siswa-1"
        queue.add(pendingPunch("punch-siswa"))
        userId = "guru-1"

        assertEquals(listOf("punch-guru"), queue.getAll().map { it.clientRequestId })
    }

    @Test
    fun `removing one account's entry leaves the other's alone`() = runTest {
        queue.add(pendingPunch("punch-guru"))
        userId = "siswa-1"
        queue.add(pendingPunch("punch-siswa"))

        queue.remove("punch-siswa")

        assertTrue(queue.getAll().isEmpty())
        userId = "guru-1"
        assertEquals(listOf("punch-guru"), queue.getAll().map { it.clientRequestId })
    }

    @Test
    fun `a refusal is not shown to the account that signs in next`() = runTest {
        failures.add(failedPunch("punch-guru"))

        userId = "siswa-1"

        assertTrue(failures.getAll().isEmpty())
    }

    @Test
    fun `today's evidence is not shown to the account that signs in next`() = runTest {
        evidence.save(evidence(date = "2026-08-04"))

        userId = "siswa-1"

        assertTrue(evidence.getForDate("2026-08-04").isEmpty())
    }

    @Test
    fun `the photo sweep still sees a punch queued by another account`() = runTest {
        queue.add(pendingPunch("punch-guru").copy(localPhotoFilePath = "/photos/guru.jpg"))
        failures.add(failedPunch("refused-guru").copy(photoFilePath = "/photos/refused.jpg"))

        userId = "siswa-1"

        assertEquals(
            listOf("/photos/guru.jpg"),
            queue.getAllForEveryUser().mapNotNull { it.localPhotoFilePath }
        )
        assertEquals(
            listOf("/photos/refused.jpg"),
            failures.getAllForEveryUser().mapNotNull { it.photoFilePath }
        )
    }

    @Test
    fun `a queue left by an earlier build is inherited rather than dropped`() = runTest {
        preferences.write("pending_punches", """[{"clientRequestId":"punch-from-before"}]""")

        assertEquals(listOf("punch-from-before"), queue.getAll().map { it.clientRequestId })
    }

    @Test
    fun `and is only inherited once, by the account that was signed in`() = runTest {
        preferences.write("pending_punches", """[{"clientRequestId":"punch-from-before"}]""")

        queue.add(pendingPunch("punch-guru")) // first write moves it under guru-1
        userId = "siswa-1"

        assertTrue(queue.getAll().isEmpty())
    }

    private fun pendingPunch(clientRequestId: String) = AttendancePendingPunch(
        clientRequestId = clientRequestId,
        slotId = "slot-1",
        isCheckIn = true,
        latitude = 0.0,
        longitude = 0.0,
        accuracyMeters = null,
        reasonCode = null,
        note = null,
        localPhotoFilePath = null,
        queuedAtEpochMillis = 0L
    )

    private fun failedPunch(clientRequestId: String) = AttendanceFailedPunch(
        clientRequestId = clientRequestId,
        slotId = "slot-1",
        isCheckIn = true,
        reasonCode = null,
        note = null,
        photoFilePath = null,
        message = "Di luar jam presensi",
        queuedAtEpochMillis = 0L,
        failedAtEpochMillis = 0L
    )

    private fun evidence(date: String) = AttendancePunchEvidence(
        date = date,
        slotId = "slot-1",
        isCheckIn = true,
        photoFilePath = null,
        note = null,
        reasonCode = null,
        reasonLabel = null,
        recordedAtEpochMillis = 0L
    )

    /** See [AttendanceEvidenceStoreTest] for why this is not a file-backed store. */
    private class InMemoryPreferences : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        private val mutex = Mutex()

        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            mutex.withLock { transform(state.value).also { state.value = it } }

        /** Seeds a raw key, standing in for what an earlier build of the app left behind. */
        suspend fun write(key: String, value: String) {
            edit { prefs -> prefs[stringPreferencesKey(key)] = value }
        }
    }
}
