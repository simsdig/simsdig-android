package com.android.feature.roombooking.ui.create

import com.android.core.common.Resource
import com.android.feature.roombooking.FakeRoomBookingRepository
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.usecase.CreateRoomBookingUseCase
import com.android.feature.roombooking.domain.usecase.GetBookableRoomsUseCase
import com.android.feature.roombooking.record
import com.android.feature.roombooking.room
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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The booking form. Every rule here is enforced twice — once by `canSubmit` to grey the button out,
 * and once inside `submit()` with a message per field — and the two do not agree, which is why the
 * messages are pinned on their own fields rather than through the button.
 *
 * Every date is anchored on `LocalDate.now()`, because `submit()` reads the real clock: a hard-coded
 * 2026 date would be a test that quietly starts failing on its own once that date is in the past.
 *
 * The four use cases are wired for real over the fake repository — they are five lines each, and
 * stubbing them out would leave the `Resource.Loading` tick they exist to emit untested.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomBookingCreateViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeRoomBookingRepository()
    private val today: LocalDate = LocalDate.now()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = RoomBookingCreateViewModel(
        getBookableRooms = GetBookableRoomsUseCase(repository),
        createBooking = CreateRoomBookingUseCase(repository),
    )

    private val twoRooms = listOf(
        room(id = "room-1", name = "Aula Serbaguna"),
        room(id = "room-2", name = "Lab Fisika", buildingName = "Gedung B"),
    )

    private fun TestScope.startedViewModel(
        rooms: List<Room> = twoRooms,
        preselect: String = "room-1",
    ): RoomBookingCreateViewModel {
        repository.roomsResult = Resource.Success(rooms)
        val vm = viewModel()
        vm.start(preselect)
        advanceUntilIdle()
        return vm
    }

    /** Filled far enough that only the field under test can still fail validation. */
    private fun RoomBookingCreateViewModel.fillValidForm(
        startDate: LocalDate = today.plusDays(1),
        endDate: LocalDate = today.plusDays(1),
        startTime: String = "08:00",
        endTime: String = "10:00",
        purpose: String = "Rapat OSIS",
    ) {
        onStartDateChange(startDate.toString()) // pulls the end date along, so it goes first
        onEndDateChange(endDate.toString())
        onStartTimeChange(startTime)
        onEndTimeChange(endTime)
        onPurposeChange(purpose)
    }

    // ---------- start / retryLoad ----------

    @Test
    fun `the room tapped on the list arrives pre-selected`() = runTest {
        val vm = startedViewModel(preselect = "room-2")

        assertEquals("room-2", vm.uiState.value.selectedRoom?.id)
        assertEquals(listOf("room-1", "room-2"), vm.uiState.value.rooms.map { it.id })
        assertEquals(listOf(false), repository.roomsCalls)
    }

    /** The screen re-enters `start` on every recomposition; only the first one may load. */
    @Test
    fun `starting twice loads once and keeps the first selection`() = runTest {
        val vm = startedViewModel(preselect = "room-2")

        vm.start("room-1")
        advanceUntilIdle()

        assertEquals(1, repository.roomsCalls.size)
        assertEquals("room-2", vm.uiState.value.selectedRoom?.id)
    }

    /**
     * A room id that matches nothing falls through to the first room in the list — silently. The
     * reader tapped one room and the form opens on another, with nothing saying so.
     */
    @Test
    fun `an id matching no room falls back to the first one with no warning`() = runTest {
        val vm = startedViewModel(preselect = "room-99")

        assertEquals("room-1", vm.uiState.value.selectedRoom?.id)
        assertNull(vm.uiState.value.loadError)
    }

    @Test
    fun `opening the form straight from the menu selects the first room`() = runTest {
        val vm = startedViewModel(preselect = "")

        assertEquals("room-1", vm.uiState.value.selectedRoom?.id)
    }

    @Test
    fun `an empty room list leaves nothing selected`() = runTest {
        val vm = startedViewModel(rooms = emptyList())

        assertNull(vm.uiState.value.selectedRoom)
        assertFalse(vm.uiState.value.canSubmit)
    }

    @Test
    fun `a room list that will not load blocks the form and says why`() = runTest {
        repository.roomsResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.start("room-1")
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)
        assertFalse(vm.uiState.value.loadingRooms)
        assertEquals(
            listOf(RoomBookingCreateEffect.ShowToast("Masalah koneksi internet")),
            effects,
        )
    }

    /**
     * `retryLoad()` re-runs the load with `selectedRoom?.id` — which is still null after a failed
     * `start`, because nothing was ever selected. So the retry that finally succeeds hands the reader
     * the *first* room, not the one they tapped to get here.
     */
    @Test
    fun `a retry after a failed load loses the room the reader tapped`() = runTest {
        repository.roomsResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        vm.start("room-2")
        advanceUntilIdle()

        repository.roomsResult = Resource.Success(twoRooms)
        vm.retryLoad()
        advanceUntilIdle()

        assertEquals("room-1", vm.uiState.value.selectedRoom?.id)
        assertNull(vm.uiState.value.loadError)
    }

    @Test
    fun `a retry while the first load is still in flight is ignored`() = runTest {
        repository.roomsGate = CompletableDeferred()
        val vm = viewModel()
        vm.start("room-1")
        advanceUntilIdle()

        assertTrue("nothing is on screen yet, so the spinner is the whole screen", vm.uiState.value.loadingRooms)

        vm.retryLoad()
        advanceUntilIdle()

        assertEquals(1, repository.roomsCalls.size)

        repository.roomsGate?.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.loadingRooms)
    }

    /** The blocking spinner is for an empty screen only; a reload over loaded rooms is silent. */
    @Test
    fun `a reload over an already loaded list never shows the blocking spinner`() = runTest {
        val vm = startedViewModel()

        repository.roomsGate = CompletableDeferred()
        vm.retryLoad()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.loadingRooms)
        assertEquals(listOf("room-1", "room-2"), vm.uiState.value.rooms.map { it.id })

        repository.roomsGate?.complete(Unit)
        advanceUntilIdle()
    }

    // ---------- the fields ----------

    @Test
    fun `picking a room clears the message about not having picked one`() = runTest {
        val vm = startedViewModel(rooms = emptyList())
        vm.fillValidForm()
        vm.submit()
        advanceUntilIdle()
        assertEquals("Pilih ruangan", vm.uiState.value.roomError)

        vm.onRoomChange(room(id = "room-3", name = "Perpustakaan"))

        assertEquals("room-3", vm.uiState.value.selectedRoom?.id)
        assertNull(vm.uiState.value.roomError)
    }

    /**
     * A same-day booking needs no second tap: setting the start date drags a blank or earlier end
     * date along with it. The comparison is a plain string one, which is only correct because both
     * values are `yyyy-MM-dd` — the one format where lexical and chronological order agree.
     */
    @Test
    fun `setting the start date pulls a blank end date along`() = runTest {
        val vm = startedViewModel()

        vm.onStartDateChange("2026-08-03")

        assertEquals("2026-08-03", vm.uiState.value.startDate)
        assertEquals("2026-08-03", vm.uiState.value.endDate)
    }

    @Test
    fun `moving the start date past the end date drags the end date with it`() = runTest {
        val vm = startedViewModel()
        vm.onStartDateChange("2026-08-03")
        vm.onEndDateChange("2026-08-05")

        vm.onStartDateChange("2026-08-09")

        assertEquals("2026-08-09", vm.uiState.value.endDate)
    }

    @Test
    fun `a multi-day range survives a start date that still fits inside it`() = runTest {
        val vm = startedViewModel()
        vm.onStartDateChange("2026-08-03")
        vm.onEndDateChange("2026-08-31")

        vm.onStartDateChange("2026-08-09")

        assertEquals("2026-08-31", vm.uiState.value.endDate)
    }

    @Test
    fun `the purpose is capped at five hundred characters as it is typed`() = runTest {
        val vm = startedViewModel()

        vm.onPurposeChange("a".repeat(600))

        assertEquals(500, vm.uiState.value.purpose.length)
    }

    // ---------- submit: one message per field ----------

    @Test
    fun `with no room picked, nothing is sent and the room says so`() = runTest {
        val vm = startedViewModel(rooms = emptyList())
        vm.fillValidForm()

        vm.submit()
        advanceUntilIdle()

        assertEquals("Pilih ruangan", vm.uiState.value.roomError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `an empty start date says to pick one`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm()
        vm.onStartDateChange("")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Pilih tanggal mulai", vm.uiState.value.startDateError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `yesterday is refused as a start date`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today.minusDays(1), endDate = today.plusDays(1))

        vm.submit()
        advanceUntilIdle()

        assertEquals("Tanggal mulai sudah lewat", vm.uiState.value.startDateError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `today is not in the past, so today is bookable`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today, endDate = today, startTime = "23:58", endTime = "23:59")

        vm.submit()
        advanceUntilIdle()

        assertNull(vm.uiState.value.startDateError)
    }

    @Test
    fun `a start more than a year out is refused`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today.plusYears(1).plusDays(1), endDate = today.plusYears(1).plusDays(1))

        vm.submit()
        advanceUntilIdle()

        assertEquals("Maksimal 1 tahun ke depan", vm.uiState.value.startDateError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `an empty end date says to pick one`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm()
        vm.onEndDateChange("")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Pilih tanggal selesai", vm.uiState.value.endDateError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `an end date before the start date is refused`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today.plusDays(5))
        vm.onEndDateChange(today.plusDays(2).toString())

        vm.submit()
        advanceUntilIdle()

        assertEquals("Tidak boleh sebelum tanggal mulai", vm.uiState.value.endDateError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `an end more than a year out is refused`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today.plusDays(1), endDate = today.plusYears(1).plusDays(1))

        vm.submit()
        advanceUntilIdle()

        assertEquals("Maksimal 1 tahun ke depan", vm.uiState.value.endDateError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    /**
     * The API caps a create at 366 slots, and the form restates it. Reaching that message needs a
     * start date already in the past: with a valid start, the one-year cap on the end date bounds the
     * range at 366 days anyway, so the two rules overlap almost exactly. The message is real all the
     * same — a reader who picked last week and then next August sees it.
     */
    @Test
    fun `a range longer than the API's slot cap is refused`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today.minusDays(1), endDate = today.plusYears(1))

        vm.submit()
        advanceUntilIdle()

        assertEquals("Maksimal 366 hari sekali ajukan", vm.uiState.value.endDateError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `an empty start time says to pick one`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm()
        vm.onStartTimeChange("")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Pilih jam mulai", vm.uiState.value.startTimeError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    /**
     * Only the *first* day can be in the past — every later slot starts a full day further out — so
     * the clock check is made against `LocalDateTime.of(startDate, startTime)` and nothing else.
     */
    @Test
    fun `a start time already gone today is refused`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today, endDate = today, startTime = "00:00", endTime = "23:59")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Waktu mulai sudah lewat", vm.uiState.value.startTimeError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `the same clock time tomorrow is fine`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(startDate = today.plusDays(1), endDate = today.plusDays(1), startTime = "00:00")

        vm.submit()
        advanceUntilIdle()

        assertNull(vm.uiState.value.startTimeError)
        assertEquals(1, repository.createCalls.size)
    }

    @Test
    fun `an empty end time says to pick one`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm()
        vm.onEndTimeChange("")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Pilih jam selesai", vm.uiState.value.endTimeError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    /**
     * The clock window repeats on every day of the range and never runs overnight, so an end time
     * equal to the start is a zero-length booking rather than a 24-hour one, and is refused.
     */
    @Test
    fun `an end time that is not after the start time is refused, equal included`() = runTest {
        val equal = startedViewModel()
        equal.fillValidForm(startTime = "08:00", endTime = "08:00")
        equal.submit()
        advanceUntilIdle()
        assertEquals("Harus setelah jam mulai", equal.uiState.value.endTimeError)

        val earlier = startedViewModel()
        earlier.fillValidForm(startTime = "08:00", endTime = "07:00")
        earlier.submit()
        advanceUntilIdle()
        assertEquals("Harus setelah jam mulai", earlier.uiState.value.endTimeError)

        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `an empty purpose is refused`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(purpose = "   ")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Isi keperluan peminjaman", vm.uiState.value.purposeError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `every field that is wrong is told off in the same pass`() = runTest {
        val vm = startedViewModel(rooms = emptyList())

        vm.submit()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("Pilih ruangan", state.roomError)
        assertEquals("Pilih tanggal mulai", state.startDateError)
        assertEquals("Pilih tanggal selesai", state.endDateError)
        assertEquals("Pilih jam mulai", state.startTimeError)
        assertEquals("Pilih jam selesai", state.endTimeError)
        assertEquals("Isi keperluan peminjaman", state.purposeError)
        assertEquals(emptyList<Any>(), repository.createCalls)
    }

    @Test
    fun `fixing a field clears its message without touching the others`() = runTest {
        val vm = startedViewModel(rooms = emptyList())
        vm.submit()
        advanceUntilIdle()

        vm.onPurposeChange("Rapat OSIS")

        assertNull(vm.uiState.value.purposeError)
        assertEquals("Pilih ruangan", vm.uiState.value.roomError)
    }

    /**
     * A value the pickers cannot produce — an unparseable time — passes every per-field rule and is
     * then stopped by the final null guard, which has no message. The button looks alive and the tap
     * does nothing at all. Pinned as the behaviour it is; the pickers are what keep it unreachable.
     */
    @Test
    fun `an unparseable time is refused silently, with nothing on any field`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm()
        vm.onStartTimeChange("25:00")

        vm.submit()
        advanceUntilIdle()

        assertNull(vm.uiState.value.startTimeError)
        assertEquals(emptyList<Any>(), repository.createCalls)
        assertTrue("the button is still offered", vm.uiState.value.canSubmit)
    }

    // ---------- submit: the happy path ----------

    @Test
    fun `a valid one-day request sends one slot and says so in the singular`() = runTest {
        val vm = startedViewModel(preselect = "room-2")
        val effects = record(vm.effect)
        vm.fillValidForm(startDate = today.plusDays(1), endDate = today.plusDays(1))

        vm.submit()
        advanceUntilIdle()

        val call = repository.createCalls.single()
        assertEquals("room-2", call.roomId)
        assertEquals("Rapat OSIS", call.purpose)
        assertEquals(
            listOf(LocalDateTime.of(today.plusDays(1), LocalTime.of(8, 0))),
            call.slots.map { it.startAt },
        )
        assertEquals(
            listOf(
                RoomBookingCreateEffect.ShowToast("Peminjaman berhasil diajukan"),
                RoomBookingCreateEffect.NavigateToBookings,
            ),
            effects,
        )
    }

    /**
     * The whole reason `_effect` is `Channel.BUFFERED`: the toast and the navigation are sent in the
     * same frame, and a rendezvous channel would drop whichever one no receiver was waiting on. Both
     * have to arrive, and in this order — the reader has to read the count before the screen leaves.
     */
    @Test
    fun `a three-day request sends one slot per day and counts them in the toast`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect)
        vm.fillValidForm(startDate = today.plusDays(1), endDate = today.plusDays(3))

        vm.submit()
        advanceUntilIdle()

        val call = repository.createCalls.single()
        assertEquals(3, call.slots.size)
        assertEquals(
            listOf(today.plusDays(1), today.plusDays(2), today.plusDays(3)),
            call.slots.map { it.startAt.toLocalDate() },
        )
        // No slot straddles a night: the room is free between the days.
        assertTrue(call.slots.all { it.startAt.toLocalDate() == it.endAt.toLocalDate() })
        assertEquals(
            listOf(
                RoomBookingCreateEffect.ShowToast("3 peminjaman berhasil diajukan"),
                RoomBookingCreateEffect.NavigateToBookings,
            ),
            effects,
        )
        assertFalse(vm.uiState.value.submitting)
    }

    @Test
    fun `the purpose is trimmed on its way to the request`() = runTest {
        val vm = startedViewModel()
        vm.fillValidForm(purpose = "   Rapat OSIS   ")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Rapat OSIS", repository.createCalls.single().purpose)
    }

    /** A clash is the server's answer, not the client's: the form stays put and only toasts. */
    @Test
    fun `a refused request toasts the server's own sentence and stays on the form`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect)
        repository.createResult = Resource.Error("Andi sudah memesan ruang pada 5 Agustus 2026 (E-620004)")
        vm.fillValidForm()

        vm.submit()
        advanceUntilIdle()

        assertEquals(
            listOf(RoomBookingCreateEffect.ShowToast("Andi sudah memesan ruang pada 5 Agustus 2026 (E-620004)")),
            effects,
        )
        assertFalse(vm.uiState.value.submitting)
    }

    @Test
    fun `a second tap while the first is still in flight sends nothing more`() = runTest {
        val vm = startedViewModel()
        repository.createGate = CompletableDeferred()
        vm.fillValidForm()

        vm.submit()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.submitting)

        vm.submit()
        advanceUntilIdle()
        assertEquals(1, repository.createCalls.size)

        repository.createGate?.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.submitting)
    }
}
