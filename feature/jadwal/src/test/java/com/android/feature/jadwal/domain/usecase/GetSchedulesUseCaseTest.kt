package com.android.feature.jadwal.domain.usecase

import com.android.core.common.Resource
import com.android.feature.jadwal.FakeJadwalRepository
import com.android.feature.jadwal.scheduleEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetSchedulesUseCaseTest {

    private val repository = FakeJadwalRepository()
    private val useCase = GetSchedulesUseCase(repository)

    /**
     * The loading tick is emitted by the use case rather than the repository, so it is there even on
     * a read the repository answers from its cache without suspending at all.
     */
    @Test
    fun `the spinner is emitted before the timetable`() = runTest {
        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "schedule-1"))) }

        val emissions = useCase().toList()

        assertTrue(emissions.first() is Resource.Loading)
        assertEquals(listOf("schedule-1"), (emissions.last() as Resource.Success).data!!.map { it.id })
        assertEquals(2, emissions.size)
    }

    @Test
    fun `a failure is passed on as it came, after the same spinner`() = runTest {
        repository.answer = { Resource.Error("Masalah koneksi internet") }

        val emissions = useCase().toList()

        assertTrue(emissions.first() is Resource.Loading)
        assertEquals("Masalah koneksi internet", emissions.last().message)
    }

    /** Pull-to-refresh is the only caller that asks for one; everything else takes the cache. */
    @Test
    fun `forceRefresh is off unless it is asked for`() = runTest {
        useCase().toList()
        useCase(forceRefresh = true).toList()

        assertEquals(listOf(false, true), repository.calls)
    }

    /** Cold, like every other read in the app: nothing is asked for until somebody collects. */
    @Test
    fun `nothing is read until the flow is collected`() = runTest {
        useCase(forceRefresh = true)

        assertEquals(emptyList<Boolean>(), repository.calls)
    }
}
