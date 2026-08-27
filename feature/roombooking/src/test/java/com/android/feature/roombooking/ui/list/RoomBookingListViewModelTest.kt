package com.android.feature.roombooking.ui.list

import com.android.core.common.Resource
import com.android.feature.roombooking.FakeRoomBookingRepository
import com.android.feature.roombooking.booking
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.usecase.CancelRoomBookingUseCase
import com.android.feature.roombooking.domain.usecase.GetBookableRoomsUseCase
import com.android.feature.roombooking.domain.usecase.GetMyBookingsUseCase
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

/**
 * The two-tab list. What matters here is *which* read each intent triggers and with what
 * `forceRefresh` — the tab is lazy, the pull-to-refresh is not, and a cancel has to force the
 * bookings back off the wire or the sheet closes onto a row that still says PENDING.
 *
 * The use cases are wired for real over the fake repository rather than stubbed, so the
 * `Resource.Loading` tick each of them exists to emit is part of what these tests exercise.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomBookingListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeRoomBookingRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = RoomBookingListViewModel(
        getBookableRooms = GetBookableRoomsUseCase(repository),
        getMyBookings = GetMyBookingsUseCase(repository),
        cancelBooking = CancelRoomBookingUseCase(repository),
    )

    private fun TestScope.startedViewModel(): RoomBookingListViewModel {
        val vm = viewModel()
        advanceUntilIdle()
        return vm
    }

    // ---------- the tabs ----------

    /** Opening the screen reads the rooms tab only; the bookings tab costs a second request. */
    @Test
    fun `the screen opens on the rooms tab and reads nothing else`() = runTest {
        val vm = startedViewModel()

        assertEquals(RoomBookingTab.ROOMS, vm.uiState.value.selectedTab)
        assertEquals(listOf(false), repository.roomsCalls)
        assertEquals(emptyList<Any>(), repository.bookingsCalls)
        assertEquals(listOf("room-1"), vm.uiState.value.rooms.map { it.id })
    }

    @Test
    fun `switching to my bookings loads them, switching back does not reload the rooms`() = runTest {
        val vm = startedViewModel()

        vm.selectTab(RoomBookingTab.MY_BOOKINGS)
        advanceUntilIdle()

        assertEquals(RoomBookingTab.MY_BOOKINGS, vm.uiState.value.selectedTab)
        assertEquals(listOf(false), repository.bookingsCalls)
        assertEquals(listOf("booking-1"), vm.uiState.value.bookings.map { it.id })

        vm.selectTab(RoomBookingTab.ROOMS)
        advanceUntilIdle()

        assertEquals(1, repository.roomsCalls.size)
        assertEquals(1, repository.bookingsCalls.size)
    }

    /**
     * Re-entering the tab asks again — without forcing — so a create or cancel made in between shows
     * up. The repository's two-minute cache is what keeps that from being a request every tap.
     */
    @Test
    fun `re-entering the bookings tab asks again, leaving the cache to decide`() = runTest {
        val vm = startedViewModel()

        vm.selectTab(RoomBookingTab.MY_BOOKINGS)
        advanceUntilIdle()
        vm.selectTab(RoomBookingTab.ROOMS)
        advanceUntilIdle()
        vm.selectTab(RoomBookingTab.MY_BOOKINGS)
        advanceUntilIdle()

        assertEquals(listOf(false, false), repository.bookingsCalls)
    }

    // ---------- refresh / retry ----------

    @Test
    fun `a pull to refresh forces whichever tab is showing`() = runTest {
        val vm = startedViewModel()

        vm.refresh()
        advanceUntilIdle()
        assertEquals(listOf(false, true), repository.roomsCalls)
        assertEquals(emptyList<Any>(), repository.bookingsCalls)

        vm.selectTab(RoomBookingTab.MY_BOOKINGS)
        advanceUntilIdle()
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.bookingsCalls)
        assertEquals(2, repository.roomsCalls.size)
    }

    @Test
    fun `the retry button on the error banner is the same refresh`() = runTest {
        val vm = startedViewModel()

        vm.retry()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.roomsCalls)
    }

    /** A forced read is a bar at the top, never the blocking spinner over content already there. */
    @Test
    fun `a refresh over loaded rooms shows the refreshing bar, not the spinner`() = runTest {
        val vm = startedViewModel()
        repository.roomsGate = CompletableDeferred()

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.roomsRefreshing)
        assertFalse(vm.uiState.value.roomsLoading)
        assertEquals(listOf("room-1"), vm.uiState.value.rooms.map { it.id })

        repository.roomsGate?.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.roomsRefreshing)
    }

    // ---------- failures ----------

    @Test
    fun `a rooms read that fails leaves a banner and a toast`() = runTest {
        repository.roomsResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.roomsError)
        assertTrue("nothing is on screen to keep, so the banner takes over", vm.uiState.value.roomsShowError)
        assertEquals(listOf(RoomBookingListEffect.ShowToast("Masalah koneksi internet")), effects)
    }

    @Test
    fun `a bookings read that fails leaves a banner and a toast`() = runTest {
        repository.bookingsResult = Resource.Error("Terjadi kesalahan server")
        val vm = startedViewModel()
        val effects = record(vm.effect)

        vm.selectTab(RoomBookingTab.MY_BOOKINGS)
        advanceUntilIdle()

        assertEquals("Terjadi kesalahan server", vm.uiState.value.bookingsError)
        assertTrue(vm.uiState.value.bookingsShowError)
        assertEquals(listOf(RoomBookingListEffect.ShowToast("Terjadi kesalahan server")), effects)
    }

    /** Stale rooms beat an error banner: a failed refresh over content is a toast and nothing more. */
    @Test
    fun `a refresh that fails over loaded rooms keeps them on screen`() = runTest {
        val vm = startedViewModel()
        repository.roomsResult = Resource.Error("Masalah koneksi internet")

        vm.refresh()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.roomsError)
        assertFalse("the rows are still there, so the banner stays away", vm.uiState.value.roomsShowError)
        assertEquals(listOf("room-1"), vm.uiState.value.rooms.map { it.id })
    }

    // ---------- the search field and the chips ----------

    @Test
    fun `the search query and the status chip are held on the state`() = runTest {
        val vm = startedViewModel()

        vm.onRoomQueryChange("lab")
        assertEquals("lab", vm.uiState.value.roomQuery)

        vm.onStatusFilterChange(BookingStatus.APPROVED)
        assertEquals(BookingStatus.APPROVED, vm.uiState.value.statusFilter)

        vm.onStatusFilterChange(null) // "Semua"
        assertNull(vm.uiState.value.statusFilter)
    }

    // ---------- navigation and the sheet ----------

    @Test
    fun `tapping a room opens the form on that room`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect)

        vm.openRoom("room-7")
        advanceUntilIdle()

        assertEquals(listOf(RoomBookingListEffect.NavigateToCreate("room-7")), effects)
    }

    @Test
    fun `tapping a booking opens the sheet and dismissing closes it`() = runTest {
        val vm = startedViewModel()
        val selected = booking(id = "booking-9")

        vm.openBooking(selected)
        assertEquals("booking-9", vm.uiState.value.selectedBooking?.id)

        vm.dismissSheet()
        assertNull(vm.uiState.value.selectedBooking)
    }

    // ---------- cancelling ----------

    @Test
    fun `cancelling with no sheet open does nothing at all`() = runTest {
        val vm = startedViewModel()

        vm.cancelSelectedBooking()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.cancelCalls)
        assertFalse(vm.uiState.value.cancelling)
    }

    /**
     * A cancel that lands closes the sheet and forces the bookings back off the wire — the repository
     * cleared its cache, but only a `forceRefresh` read gets past the *rooms*-tab-shaped assumption
     * that the list on screen is still current.
     */
    @Test
    fun `a cancel that lands closes the sheet, says so, and forces a reload`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect)
        vm.selectTab(RoomBookingTab.MY_BOOKINGS)
        advanceUntilIdle()
        vm.openBooking(booking(id = "booking-9"))

        vm.cancelSelectedBooking()
        advanceUntilIdle()

        assertEquals(listOf("booking-9"), repository.cancelCalls)
        assertNull(vm.uiState.value.selectedBooking)
        assertFalse(vm.uiState.value.cancelling)
        assertEquals(listOf(RoomBookingListEffect.ShowToast("Peminjaman dibatalkan")), effects)
        assertEquals(listOf(false, true), repository.bookingsCalls)
    }

    /** A refused cancel leaves the sheet open — the reader is still looking at what failed. */
    @Test
    fun `a refused cancel keeps the sheet open and toasts the server's reason`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect)
        repository.cancelResult = Resource.Error("Peminjaman ini tidak bisa dibatalkan")
        vm.openBooking(booking(id = "booking-9"))

        vm.cancelSelectedBooking()
        advanceUntilIdle()

        assertEquals("booking-9", vm.uiState.value.selectedBooking?.id)
        assertFalse(vm.uiState.value.cancelling)
        assertEquals(
            listOf(RoomBookingListEffect.ShowToast("Peminjaman ini tidak bisa dibatalkan")),
            effects,
        )
        assertEquals(emptyList<Any>(), repository.bookingsCalls)
    }

    @Test
    fun `the cancel button reports itself busy and then stops`() = runTest {
        val vm = startedViewModel()
        repository.cancelGate = CompletableDeferred()
        vm.openBooking(booking(id = "booking-9"))

        vm.cancelSelectedBooking()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.cancelling)
        assertEquals("booking-9", vm.uiState.value.selectedBooking?.id)

        repository.cancelGate?.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.cancelling)
        assertNull(vm.uiState.value.selectedBooking)
    }

    @Test
    fun `the room list the tab shows is the one the repository handed over`() = runTest {
        repository.roomsResult = Resource.Success(
            listOf(room(id = "room-1"), room(id = "room-2", name = "Lab Fisika")),
        )
        val vm = startedViewModel()

        assertEquals(listOf("room-1", "room-2"), vm.uiState.value.visibleRooms.map { it.id })
        assertFalse(vm.uiState.value.roomsEmpty)
    }
}
