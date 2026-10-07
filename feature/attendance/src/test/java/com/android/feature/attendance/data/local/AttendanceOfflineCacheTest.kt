package com.android.feature.attendance.data.local

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.feature.attendance.InMemoryPreferences
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/**
 * The offline copies are one account's answers from the server (KB SG-A-12 rules 101 to 104): read
 * back only by that account, never by someone signed in after it, and gone on sign-out.
 */
class AttendanceOfflineCacheTest {

    private val preferences = InMemoryPreferences()
    private var userId: String? = "guru-1"
    private val cache = AttendanceOfflineCache(preferences) { userId }

    private val october = AttendanceOfflineCache.Entry.historyMonth(YearMonth.of(2026, 10))

    private fun month(vararg dates: String) = AttendanceRecordListResponse(
        success = true,
        result = dates.map { AttendanceRecordDto(id = "r-$it", date = it, outcome = "PRESENT") }
    )

    @Test
    fun `a copy reads back as it was written`() = runTest {
        cache.write(october, month("2026-10-01", "2026-10-02"))

        val read = cache.read(october, AttendanceRecordListResponse::class.java)

        assertEquals(listOf("2026-10-01", "2026-10-02"), read?.result?.map { it.date })
    }

    @Test
    fun `a newer answer replaces the copy`() = runTest {
        cache.write(october, month("2026-10-01"))
        cache.write(october, month("2026-10-01", "2026-10-02"))

        assertEquals(2, cache.read(october, AttendanceRecordListResponse::class.java)?.result?.size)
    }

    @Test
    fun `another account never sees the copy`() = runTest {
        cache.write(october, month("2026-10-01"))

        userId = "siswa-1"

        assertNull(cache.read(october, AttendanceRecordListResponse::class.java))
    }

    @Test
    fun `nothing is read or written while no one is signed in`() = runTest {
        cache.write(october, month("2026-10-01"))
        userId = null

        assertNull(cache.read(october, AttendanceRecordListResponse::class.java))
        cache.write(october, month("2026-10-09"))
        userId = "guru-1"
        assertEquals(listOf("2026-10-01"), cache.read(october, AttendanceRecordListResponse::class.java)?.result?.map { it.date })
    }

    @Test
    fun `sign-out deletes every account's copies`() = runTest {
        cache.write(october, month("2026-10-01"))
        userId = "siswa-1"
        cache.write(AttendanceOfflineCache.Entry.CONFIG, month("2026-10-02"))

        cache.onSignedOut()

        assertTrue(preferences.data.first().asMap().isEmpty())
        assertNull(cache.read(AttendanceOfflineCache.Entry.CONFIG, AttendanceRecordListResponse::class.java))
        userId = "guru-1"
        assertNull(cache.read(october, AttendanceRecordListResponse::class.java))
    }

    @Test
    fun `a copy that no longer decodes is no copy`() = runTest {
        preferences.edit { it[stringPreferencesKey("${october}_guru-1")] = "{not json" }

        assertNull(cache.read(october, AttendanceRecordListResponse::class.java))
    }
}
