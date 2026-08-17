package com.android.feature.jadwal.ui.jadwal

import com.android.core.common.Resource
import com.android.feature.jadwal.FakeJadwalRepository
import com.android.feature.jadwal.domain.usecase.GetSchedulesUseCase
import com.android.feature.jadwal.record
import com.android.feature.jadwal.scheduleEntry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JadwalViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeJadwalRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = JadwalViewModel(GetSchedulesUseCase(repository))

    // ---- the first load ----

    @Test
    fun `the timetable is read once when the screen opens, from the cache`() = runTest {
        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1))) }

        val vm = started()

        assertEquals(listOf(false), repository.calls)
        assertEquals(listOf("senin-1"), vm.uiState.value.allEntries.map { it.id })
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `the spinner is up while the first read is in flight and down after it`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
    }

    // ---- which day the screen opens on ----

    /**
     * The opening day is the first one the data has, read Senin-first — not the raw minimum, which
     * would be Minggu, and not today, which this screen never asks for.
     */
    @Test
    fun `the screen opens on the first day of the school week that has lessons`() = runTest {
        repository.answer = {
            Resource.Success(
                listOf(
                    scheduleEntry(id = "sabtu-1", dayOfWeek = 6),
                    scheduleEntry(id = "minggu-1", dayOfWeek = 0),
                    scheduleEntry(id = "selasa-1", dayOfWeek = 2),
                ),
            )
        }

        assertEquals(2, started().uiState.value.selectedDay)
    }

    /** A timetable that only has Minggu still opens on it rather than on nothing. */
    @Test
    fun `a single Minggu is still the day the screen opens on`() = runTest {
        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "minggu-1", dayOfWeek = 0))) }

        assertEquals(0, started().uiState.value.selectedDay)
    }

    @Test
    fun `an empty timetable selects no day at all`() = runTest {
        repository.answer = { Resource.Success(emptyList()) }

        val vm = started()

        assertNull(vm.uiState.value.selectedDay)
        assertTrue(vm.uiState.value.isEmpty)
    }

    /** The day being read stays the day being read — a refresh must not jump back to Senin. */
    @Test
    fun `a refresh keeps the day the reader chose when it still has lessons`() = runTest {
        repository.answer = {
            Resource.Success(
                listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1), scheduleEntry(id = "kamis-1", dayOfWeek = 4)),
            )
        }
        val vm = started()
        vm.onDaySelected(4)

        vm.refresh()
        advanceUntilIdle()

        assertEquals(4, vm.uiState.value.selectedDay)
    }

    /** A day that lost its last lesson cannot stay selected, or the screen shows an empty tab. */
    @Test
    fun `a day that no longer has lessons is replaced by the first one that does`() = runTest {
        repository.answer = {
            Resource.Success(
                listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1), scheduleEntry(id = "kamis-1", dayOfWeek = 4)),
            )
        }
        val vm = started()
        vm.onDaySelected(4)

        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1))) }
        vm.refresh()
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.selectedDay)
    }

    @Test
    fun `a timetable that empties out drops the selected day with it`() = runTest {
        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1))) }
        val vm = started()
        assertEquals(1, vm.uiState.value.selectedDay)

        repository.answer = { Resource.Success(emptyList()) }
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.selectedDay)
    }

    // ---- the filters ----

    @Test
    fun `choosing a day changes the day and nothing else`() = runTest {
        repository.answer = {
            Resource.Success(
                listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1), scheduleEntry(id = "selasa-1", dayOfWeek = 2)),
            )
        }
        val vm = started()

        vm.onDaySelected(2)

        assertEquals(2, vm.uiState.value.selectedDay)
        assertEquals(listOf("selasa-1"), vm.uiState.value.visibleEntries.map { it.id })
        assertEquals("choosing a tab is not a reason to re-read the timetable", listOf(false), repository.calls)
    }

    @Test
    fun `choosing a class narrows the day, and clearing it brings the day back`() = runTest {
        repository.answer = {
            Resource.Success(
                listOf(
                    scheduleEntry(id = "senin-1", dayOfWeek = 1, classId = "class-1", className = "XII IPA 1"),
                    scheduleEntry(id = "senin-2", dayOfWeek = 1, classId = "class-2", className = "XII IPA 2"),
                ),
            )
        }
        val vm = started()

        vm.onClassSelected("class-2")
        assertEquals("class-2", vm.uiState.value.selectedClassId)
        assertEquals(listOf("senin-2"), vm.uiState.value.visibleEntries.map { it.id })

        vm.onClassSelected(null)
        assertNull(vm.uiState.value.selectedClassId)
        assertEquals(listOf("senin-1", "senin-2"), vm.uiState.value.visibleEntries.map { it.id })
    }

    @Test
    fun `a refresh leaves the class filter where the reader put it`() = runTest {
        repository.answer = {
            Resource.Success(
                listOf(
                    scheduleEntry(id = "senin-1", dayOfWeek = 1, classId = "class-1", className = "XII IPA 1"),
                    scheduleEntry(id = "senin-2", dayOfWeek = 1, classId = "class-2", className = "XII IPA 2"),
                ),
            )
        }
        val vm = started()
        vm.onClassSelected("class-2")

        vm.refresh()
        advanceUntilIdle()

        assertEquals("class-2", vm.uiState.value.selectedClassId)
    }

    // ---- refresh ----

    @Test
    fun `pull-to-refresh reaches past the cache`() = runTest {
        val vm = started()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.calls)
    }

    /**
     * Pull-to-refresh draws its own indicator, so the full-screen spinner has to stay down — the two
     * at once is the whole timetable replaced by a circle the reader did not ask for.
     */
    @Test
    fun `refresh uses its own indicator rather than the full-screen spinner`() = runTest {
        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1))) }
        val vm = started()
        val states = record(vm.uiState)

        vm.refresh()
        advanceUntilIdle()

        assertTrue("the refreshing state has to be observable at all", states.any { it.isRefreshing })
        assertTrue("never both at once", states.none { it.isRefreshing && it.isLoading })
        assertFalse(states.last().isRefreshing)
    }

    // ---- failures ----

    @Test
    fun `a failed read becomes the error state and a toast`() = runTest {
        repository.answer = { Resource.Error("Unable to authenticate you. (E-100003)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals("Unable to authenticate you. (E-100003)", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.showError)
        assertEquals(listOf(JadwalEffect.ShowToast("Unable to authenticate you. (E-100003)")), effects)
    }

    /** A failed refresh is a toast over a timetable that is still readable, not a blank screen. */
    @Test
    fun `a failed refresh leaves the lessons already on screen alone`() = runTest {
        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1))) }
        val vm = started()
        repository.answer = { Resource.Error("Masalah koneksi internet") }

        vm.refresh()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertEquals(listOf("senin-1"), vm.uiState.value.allEntries.map { it.id })
        assertEquals(1, vm.uiState.value.selectedDay)
        assertFalse("the rows are still there, so the toast is enough", vm.uiState.value.showError)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    /**
     * `Resource.Idle` is a state this screen has no reading for — neither a spinner, nor a
     * timetable, nor a refusal. Leaving the state untouched is the only honest reaction: taken for a
     * successful read it would replace the spinner with "belum ada jadwal".
     */
    @Test
    fun `a resource the screen has no reading for leaves the state where it was`() = runTest {
        repository.answer = { Resource.Idle() }

        val vm = started()

        assertTrue("still reading, not empty", vm.uiState.value.isLoading)
        assertEquals(emptyList<Any>(), vm.uiState.value.allEntries)
        assertNull(vm.uiState.value.selectedDay)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `a read that succeeds clears the error the failed one left`() = runTest {
        repository.answer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)

        repository.answer = { Resource.Success(listOf(scheduleEntry(id = "senin-1", dayOfWeek = 1))) }
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(listOf("senin-1"), vm.uiState.value.allEntries.map { it.id })
    }

    // ---- helpers ----

    private fun TestScope.started(): JadwalViewModel {
        val vm = viewModel()
        advanceUntilIdle()
        return vm
    }
}
