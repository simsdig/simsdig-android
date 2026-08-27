package com.android.feature.roombooking.ui.list

import com.android.feature.roombooking.booking
import com.android.feature.roombooking.domain.model.BookingDisplayStatus
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.room
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The list screen's derived properties — the search filter, the status chips, and the four
 * predicates that decide between content, an empty state and an error banner.
 *
 * The chips are the interesting half. They filter on `status`, which only ever holds
 * PENDING/APPROVED/REJECTED/CANCELLED, while the pill on the same card renders `displayStatus`,
 * which the server also fills with ONGOING/COMPLETED/EXPIRED. Nothing in this module compares
 * `endAt` to now, so a booking that finished yesterday reads "Selesai" on its pill and still sits
 * under "Disetujui". That is the behaviour, and it is pinned rather than fixed here.
 */
class RoomBookingListUiStateTest {

    private val aula = room(id = "room-1", name = "Aula Serbaguna", buildingName = "Gedung A")
    private val lab = room(id = "room-2", name = "Lab Fisika", buildingName = "Gedung B")
    private val noBuilding = room(id = "room-3", name = "Ruang Musik", buildingName = null)

    private fun state(
        rooms: List<Room> = listOf(aula, lab, noBuilding),
        roomQuery: String = "",
        bookings: List<RoomBooking> = emptyList(),
        statusFilter: BookingStatus? = null,
        roomsLoading: Boolean = false,
        roomsError: String? = null,
        bookingsLoading: Boolean = false,
        bookingsError: String? = null,
    ) = RoomBookingListUiState(
        roomsLoading = roomsLoading,
        rooms = rooms,
        roomQuery = roomQuery,
        roomsError = roomsError,
        bookingsLoading = bookingsLoading,
        bookings = bookings,
        statusFilter = statusFilter,
        bookingsError = bookingsError,
    )

    // ---------- visibleRooms ----------

    @Test
    fun `a blank query hides nothing`() {
        assertEquals(listOf("room-1", "room-2", "room-3"), state().visibleRooms.map { it.id })
        assertEquals(listOf("room-1", "room-2", "room-3"), state(roomQuery = "   ").visibleRooms.map { it.id })
    }

    @Test
    fun `a room is found by its name, whatever case it is typed in`() {
        assertEquals(listOf("room-2"), state(roomQuery = "lab").visibleRooms.map { it.id })
        assertEquals(listOf("room-2"), state(roomQuery = "LAB FISIKA").visibleRooms.map { it.id })
        assertEquals(listOf("room-2"), state(roomQuery = "fisika").visibleRooms.map { it.id })
    }

    @Test
    fun `a room is also found by the building it sits in`() {
        assertEquals(listOf("room-1"), state(roomQuery = "gedung a").visibleRooms.map { it.id })
        assertEquals(listOf("room-1", "room-2"), state(roomQuery = "GEDUNG").visibleRooms.map { it.id })
    }

    @Test
    fun `a room with no building is simply never matched by a building query`() {
        assertEquals(listOf("room-1", "room-2"), state(roomQuery = "gedung").visibleRooms.map { it.id })
        assertEquals(listOf("room-3"), state(roomQuery = "musik").visibleRooms.map { it.id })
    }

    @Test
    fun `a query matching nothing leaves nothing`() {
        assertEquals(emptyList<Any>(), state(roomQuery = "kolam renang").visibleRooms)
    }

    // ---------- visibleBookings ----------

    private val pending = booking(id = "b-pending", status = BookingStatus.PENDING, displayStatus = BookingDisplayStatus.PENDING)

    /** The case the DoD names: approved, already over, and still under the "Disetujui" chip. */
    private val finished = booking(
        id = "b-finished",
        status = BookingStatus.APPROVED,
        displayStatus = BookingDisplayStatus.COMPLETED,
    )
    private val approved = booking(id = "b-approved", status = BookingStatus.APPROVED, displayStatus = BookingDisplayStatus.APPROVED)
    private val rejected = booking(id = "b-rejected", status = BookingStatus.REJECTED, displayStatus = BookingDisplayStatus.REJECTED)
    private val cancelled = booking(id = "b-cancelled", status = BookingStatus.CANCELLED, displayStatus = BookingDisplayStatus.CANCELLED)
    private val unknown = booking(id = "b-unknown", status = BookingStatus.UNKNOWN, displayStatus = BookingDisplayStatus.UNKNOWN)

    private val everyBooking = listOf(pending, finished, approved, rejected, cancelled, unknown)

    @Test
    fun `the Semua chip hides nothing`() {
        assertEquals(
            everyBooking.map { it.id },
            state(bookings = everyBooking, statusFilter = null).visibleBookings.map { it.id },
        )
    }

    /**
     * The filter reads `status` and never `displayStatus`, so a booking whose window closed
     * yesterday is still what the "Disetujui" chip returns.
     */
    @Test
    fun `a finished booking is still an approved one as far as the chips are concerned`() {
        val visible = state(bookings = everyBooking, statusFilter = BookingStatus.APPROVED).visibleBookings

        assertEquals(listOf("b-finished", "b-approved"), visible.map { it.id })
        assertEquals(BookingDisplayStatus.COMPLETED, visible.first().displayStatus)
    }

    @Test
    fun `each of the other three chips returns its own status only`() {
        assertEquals(
            listOf("b-pending"),
            state(bookings = everyBooking, statusFilter = BookingStatus.PENDING).visibleBookings.map { it.id },
        )
        assertEquals(
            listOf("b-rejected"),
            state(bookings = everyBooking, statusFilter = BookingStatus.REJECTED).visibleBookings.map { it.id },
        )
        assertEquals(
            listOf("b-cancelled"),
            state(bookings = everyBooking, statusFilter = BookingStatus.CANCELLED).visibleBookings.map { it.id },
        )
    }

    /**
     * `statusChips` offers no chip for `UNKNOWN`, so a status this client does not recognise is
     * reachable under "Semua" and nowhere else — it disappears the moment any chip is picked.
     */
    @Test
    fun `a status the client does not recognise is only ever visible under Semua`() {
        BookingStatus.entries.filter { it != BookingStatus.UNKNOWN }.forEach { chip ->
            assertFalse(
                "the $chip chip must not show the unrecognised booking",
                state(bookings = everyBooking, statusFilter = chip).visibleBookings.any { it.id == "b-unknown" },
            )
        }
        assertTrue(state(bookings = everyBooking).visibleBookings.any { it.id == "b-unknown" })
    }

    // ---------- empty vs error ----------

    /** The empty state is computed off the *filtered* list: a query matching nothing shows it. */
    @Test
    fun `a search that matches nothing shows the empty state, not a blank list`() {
        assertTrue(state(roomQuery = "kolam renang").roomsEmpty)
        assertFalse(state().roomsEmpty)
    }

    @Test
    fun `a chip that matches nothing shows the empty state too`() {
        assertTrue(state(bookings = listOf(pending), statusFilter = BookingStatus.REJECTED).bookingsEmpty)
        assertFalse(state(bookings = listOf(pending), statusFilter = BookingStatus.PENDING).bookingsEmpty)
    }

    @Test
    fun `nothing is called empty while it is still loading`() {
        assertFalse(state(rooms = emptyList(), roomsLoading = true).roomsEmpty)
        assertFalse(state(bookings = emptyList(), bookingsLoading = true).bookingsEmpty)
    }

    @Test
    fun `an error is not an empty state`() {
        assertFalse(state(rooms = emptyList(), roomsError = "Masalah koneksi internet").roomsEmpty)
        assertFalse(state(bookings = emptyList(), bookingsError = "Masalah koneksi internet").bookingsEmpty)
    }

    /**
     * The error banner is computed off the *raw* list instead, so stale content beats it: a refresh
     * that fails over rows already on screen is a toast, not a screen that empties itself.
     */
    @Test
    fun `stale rows beat the error banner`() {
        assertTrue(state(rooms = emptyList(), roomsError = "Masalah koneksi internet").roomsShowError)
        assertFalse(state(roomsError = "Masalah koneksi internet").roomsShowError)

        // Even a filter hiding every row leaves the banner away — the rows themselves are still held.
        assertFalse(
            state(roomQuery = "kolam renang", roomsError = "Masalah koneksi internet").roomsShowError,
        )
    }

    @Test
    fun `the bookings tab draws the same line between stale rows and a banner`() {
        assertTrue(state(bookings = emptyList(), bookingsError = "Terjadi kesalahan server").bookingsShowError)
        assertFalse(state(bookings = listOf(pending), bookingsError = "Terjadi kesalahan server").bookingsShowError)
        assertFalse(
            state(
                bookings = listOf(pending),
                statusFilter = BookingStatus.REJECTED,
                bookingsError = "Terjadi kesalahan server",
            ).bookingsShowError,
        )
    }

    @Test
    fun `nothing shows an error while it is still loading`() {
        assertFalse(state(rooms = emptyList(), roomsLoading = true, roomsError = "x").roomsShowError)
        assertFalse(state(bookings = emptyList(), bookingsLoading = true, bookingsError = "x").bookingsShowError)
    }

    @Test
    fun `the screen starts on the rooms tab with nothing selected`() {
        val fresh = RoomBookingListUiState()

        assertEquals(RoomBookingTab.ROOMS, fresh.selectedTab)
        assertEquals(emptyList<Any>(), fresh.visibleRooms)
        assertEquals(emptyList<Any>(), fresh.visibleBookings)
        assertTrue(fresh.roomsEmpty)
        assertFalse(fresh.roomsShowError)
    }
}
