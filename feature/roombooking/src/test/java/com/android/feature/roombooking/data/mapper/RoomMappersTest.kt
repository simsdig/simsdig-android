package com.android.feature.roombooking.data.mapper

import com.android.feature.roombooking.bookingDto
import com.android.feature.roombooking.bookingListResponse
import com.android.feature.roombooking.buildingRefDto
import com.android.feature.roombooking.data.remote.dto.BookingRoomRefDto
import com.android.feature.roombooking.data.remote.dto.LocationRefDto
import com.android.feature.roombooking.data.remote.dto.RoomListResponse
import com.android.feature.roombooking.domain.model.BookingDisplayStatus
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.RoomType
import com.android.feature.roombooking.roomDto
import com.android.feature.roombooking.roomListResponse
import com.android.feature.roombooking.slot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.util.TimeZone

/**
 * The wire-to-domain edge. Two things here decide whether a row reaches the screen at all, and
 * neither of them reports when it doesn't: a room with no id or a blank name is dropped, and so is a
 * booking whose `startAt` the parser cannot read.
 *
 * Every timestamp assertion is anchored to a pinned [TimeZone], because both directions run through
 * `ZoneId.systemDefault()` — a `+08:00` hard-coded into an expected string is otherwise a test that
 * passes in Makassar and nowhere else.
 */
class RoomMappersTest {

    private val systemZone: TimeZone = TimeZone.getDefault()

    @Before
    fun pinZone() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Makassar")) // WITA, +08:00, no DST

    @After
    fun restoreZone() = TimeZone.setDefault(systemZone)

    // ---------- toRoomList ----------

    @Test
    fun `a room carries its building and location down from the nested object`() {
        val rooms = RoomMappers.toRoomList(roomListResponse(roomDto()))

        val room = rooms.single()
        assertEquals("room-1", room.id)
        assertEquals("Aula Serbaguna", room.name)
        assertEquals(RoomType.SUPPORTING_ROOM, room.type)
        assertEquals("R-101", room.code)
        assertEquals(1, room.floor)
        assertEquals(40, room.capacity)
        // The admin-only /facility/buildings and /facility/locations routes are never called; these
        // two names exist only because the room embeds them.
        assertEquals("Gedung A", room.buildingName)
        assertEquals("Kampus Utama", room.locationName)
    }

    @Test
    fun `a room with no id is dropped rather than shown unbookable`() {
        val rooms = RoomMappers.toRoomList(roomListResponse(roomDto(id = null), roomDto(id = "room-2")))

        assertEquals(listOf("room-2"), rooms.map { it.id })
    }

    @Test
    fun `a room whose name is missing or blank is dropped`() {
        val rooms = RoomMappers.toRoomList(
            roomListResponse(
                roomDto(id = "room-1", name = null),
                roomDto(id = "room-2", name = "   "),
                roomDto(id = "room-3", name = "Lab Fisika"),
            ),
        )

        assertEquals(listOf("room-3"), rooms.map { it.id })
    }

    @Test
    fun `blank optional strings become null instead of empty labels`() {
        val rooms = RoomMappers.toRoomList(
            roomListResponse(
                roomDto(
                    code = "  ",
                    image = "   ",
                    building = buildingRefDto(name = " ", location = LocationRefDto(id = "loc-1", name = "")),
                ),
            ),
        )

        val room = rooms.single()
        assertNull(room.code)
        assertNull(room.imageUrl)
        assertNull(room.buildingName)
        assertNull(room.locationName)
    }

    @Test
    fun `a room with no building at all still maps`() {
        val room = RoomMappers.toRoomList(roomListResponse(roomDto(building = null))).single()

        assertNull(room.buildingName)
        assertNull(room.locationName)
    }

    /** `Constant.getAssetUrl` only prefixes what is not already absolute. */
    @Test
    fun `a relative image is prefixed with the CDN and an absolute one is left alone`() {
        val relative = RoomMappers.toRoomList(roomListResponse(roomDto(image = "uploads/aula.jpg"))).single()
        assertEquals("https://cdn01-sgp.janjianaja.net/uploads/aula.jpg", relative.imageUrl)

        val absolute = RoomMappers.toRoomList(
            roomListResponse(roomDto(image = "https://example.test/aula.jpg")),
        ).single()
        assertEquals("https://example.test/aula.jpg", absolute.imageUrl)
    }

    @Test
    fun `a type the client does not know degrades to OTHER rather than dropping the room`() {
        val room = RoomMappers.toRoomList(roomListResponse(roomDto(type = "GREENHOUSE"))).single()

        assertEquals(RoomType.OTHER, room.type)
        assertEquals("room-1", room.id)
    }

    @Test
    fun `a response with no result is an empty list, not a failure`() {
        assertEquals(emptyList<Any>(), RoomMappers.toRoomList(RoomListResponse(success = true, result = null)))
    }

    // ---------- toBookingList ----------

    @Test
    fun `a booking maps every field the sheet renders`() {
        val booking = RoomMappers.toBookingList(
            bookingListResponse(
                bookingDto(
                    status = "APPROVED",
                    displayStatus = "ONGOING",
                    reviewNote = "Disetujui wakasek",
                ),
            ),
        ).single()

        assertEquals("booking-1", booking.id)
        assertEquals("room-1", booking.roomId)
        assertEquals("Aula Serbaguna", booking.roomName)
        assertEquals("Rapat OSIS", booking.purpose)
        assertEquals(LocalDateTime.of(2026, 8, 3, 8, 0), booking.startAt)
        assertEquals(LocalDateTime.of(2026, 8, 3, 10, 0), booking.endAt)
        assertEquals(BookingStatus.APPROVED, booking.status)
        assertEquals(BookingDisplayStatus.ONGOING, booking.displayStatus)
        assertEquals("Disetujui wakasek", booking.reviewNote)
        assertEquals("Fauzan", booking.requestedByName)
    }

    @Test
    fun `roomId falls back to the nested room and then to an empty string`() {
        val nested = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(roomId = null, room = BookingRoomRefDto(id = "room-9", name = "Lab"))),
        ).single()
        assertEquals("room-9", nested.roomId)

        val neither = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(roomId = null, room = null)),
        ).single()
        assertEquals("", neither.roomId)
    }

    @Test
    fun `a nameless room reads as Ruangan and a blank purpose as a dash`() {
        val blank = RoomMappers.toBookingList(
            bookingListResponse(
                bookingDto(purpose = "   ", room = BookingRoomRefDto(id = "room-1", name = "  ")),
            ),
        ).single()
        assertEquals("Ruangan", blank.roomName)
        assertEquals("-", blank.purpose)

        val missing = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(purpose = null, room = null)),
        ).single()
        assertEquals("Ruangan", missing.roomName)
        assertEquals("-", missing.purpose)
    }

    @Test
    fun `a blank review note and requester become null rather than empty rows in the sheet`() {
        val booking = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(reviewNote = "  ", requestedBy = null)),
        ).single()

        assertNull(booking.reviewNote)
        assertNull(booking.requestedByName)
    }

    @Test
    fun `a booking with no id is dropped`() {
        val bookings = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(id = null), bookingDto(id = "booking-2")),
        )

        assertEquals(listOf("booking-2"), bookings.map { it.id })
    }

    @Test
    fun `toBooking answers null for the same row toBookingList would drop`() {
        assertNull(RoomMappers.toBooking(bookingDto(id = null)))
        assertNull(RoomMappers.toBooking(bookingDto(startAt = "2026-08-03")))
        assertEquals("booking-1", RoomMappers.toBooking(bookingDto())?.id)
    }

    // ---------- parseDateTime ----------

    /** UTC 08:00 is 16:00 in WITA — the reader is shown their own clock, not the server's. */
    @Test
    fun `a Z timestamp is converted into the device's zone`() {
        val booking = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(startAt = "2026-07-21T08:00:00Z", endAt = "2026-07-21T10:00:00Z")),
        ).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 16, 0), booking.startAt)
        assertEquals(LocalDateTime.of(2026, 7, 21, 18, 0), booking.endAt)
    }

    @Test
    fun `a plus-seven timestamp is shifted the one hour into WITA`() {
        val booking = RoomMappers.toBookingList(
            bookingListResponse(
                bookingDto(startAt = "2026-07-21T08:00:00+07:00", endAt = "2026-07-21T10:00:00+07:00"),
            ),
        ).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 9, 0), booking.startAt)
        assertEquals(LocalDateTime.of(2026, 7, 21, 11, 0), booking.endAt)
    }

    /** No offset at all: the value is taken at face value as local time, with no shift. */
    @Test
    fun `a bare local date-time is read as-is`() {
        val booking = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(startAt = "2026-07-21T08:00:00", endAt = "2026-07-21T10:00:00")),
        ).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), booking.startAt)
        assertEquals(LocalDateTime.of(2026, 7, 21, 10, 0), booking.endAt)
    }

    /**
     * The parser refuses anything shorter than 16 characters before it even tries. `2026-07-21T08:00`
     * is exactly 16 and survives; one character less is not a malformed date on screen, it is a row
     * that never arrives.
     */
    @Test
    fun `sixteen characters is the shortest timestamp that survives`() {
        val exact = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(startAt = "2026-07-21T08:00", endAt = "2026-07-21T10:00")),
        ).single()
        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), exact.startAt)
        assertEquals(LocalDateTime.of(2026, 7, 21, 10, 0), exact.endAt)

        val oneShort = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(startAt = "2026-07-21T08:0", endAt = "2026-07-21T10:00")),
        )
        assertTrue(oneShort.isEmpty())
    }

    /**
     * The failure mode worth naming: a start that arrives as a plain date is ten characters, so the
     * whole booking disappears from "Peminjaman Saya" with no error anywhere — not a blank time, not
     * a toast, just a row the reader never learns existed.
     */
    @Test
    fun `a date-only start silently removes the booking from the list`() {
        val bookings = RoomMappers.toBookingList(
            bookingListResponse(
                bookingDto(id = "booking-1", startAt = "2026-07-21"),
                bookingDto(id = "booking-2"),
            ),
        )

        assertEquals(listOf("booking-2"), bookings.map { it.id })
    }

    @Test
    fun `an unreadable end drops the row just as an unreadable start does`() {
        val bookings = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(endAt = "besok siang jam sepuluh")),
        )

        assertTrue(bookings.isEmpty())
    }

    @Test
    fun `surrounding whitespace does not cost a booking its place in the list`() {
        val booking = RoomMappers.toBookingList(
            bookingListResponse(
                bookingDto(startAt = "  2026-07-21T08:00:00+08:00  ", endAt = " 2026-07-21T10:00:00+08:00 "),
            ),
        ).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), booking.startAt)
    }

    @Test
    fun `a null timestamp drops the row`() {
        assertTrue(RoomMappers.toBookingList(bookingListResponse(bookingDto(startAt = null))).isEmpty())
        assertTrue(RoomMappers.toBookingList(bookingListResponse(bookingDto(endAt = null))).isEmpty())
    }

    // ---------- toSlotDto ----------

    /**
     * The outgoing offset is the device's, not the server's — which is the whole reason this class
     * pins a zone. `ISO_OFFSET_DATE_TIME` writes the seconds even when they are zero, so a slot
     * built from an `HH:mm` picker goes out as `08:00:00+08:00`, exactly as the mapper documents.
     */
    @Test
    fun `a slot is serialised with the device's own offset`() {
        val dto = RoomMappers.toSlotDto(
            slot(
                startAt = LocalDateTime.of(2026, 8, 3, 8, 0),
                endAt = LocalDateTime.of(2026, 8, 3, 10, 0),
            ),
        )

        assertEquals("2026-08-03T08:00:00+08:00", dto.startAt)
        assertEquals("2026-08-03T10:00:00+08:00", dto.endAt)
    }

    @Test
    fun `the same slot leaves a Jakarta phone with the Jakarta offset`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta")) // WIB, +07:00

        val dto = RoomMappers.toSlotDto(slot(startAt = LocalDateTime.of(2026, 8, 3, 8, 0)))

        assertEquals("2026-08-03T08:00:00+07:00", dto.startAt)
    }

    @Test
    fun `a slot with seconds keeps them`() {
        val dto = RoomMappers.toSlotDto(
            slot(
                startAt = LocalDateTime.of(2026, 8, 3, 8, 0, 30),
                endAt = LocalDateTime.of(2026, 8, 3, 10, 0),
            ),
        )

        assertEquals("2026-08-03T08:00:30+08:00", dto.startAt)
    }

    /** What this app sends is what it can read back — the round trip is lossless in either zone. */
    @Test
    fun `a serialised slot parses back to the very same local time`() {
        val dto = RoomMappers.toSlotDto(slot(startAt = LocalDateTime.of(2026, 8, 3, 8, 0)))

        val booking = RoomMappers.toBookingList(
            bookingListResponse(bookingDto(startAt = dto.startAt, endAt = dto.endAt)),
        ).single()

        assertEquals(LocalDateTime.of(2026, 8, 3, 8, 0), booking.startAt)
    }
}
