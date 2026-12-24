package com.android.feature.roombooking.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.feature.roombooking.bookingDto
import com.android.feature.roombooking.bookingListResponse
import com.android.feature.roombooking.data.remote.RoomBookingApiService
import com.android.feature.roombooking.data.remote.dto.BookingActionRequest
import com.android.feature.roombooking.data.remote.dto.BookingActionResponse
import com.android.feature.roombooking.data.remote.dto.BookingDto
import com.android.feature.roombooking.data.remote.dto.BookingListResponse
import com.android.feature.roombooking.data.remote.dto.BookingUserRefDto
import com.android.feature.roombooking.data.remote.dto.CreateBookingRequest
import com.android.feature.roombooking.data.remote.dto.FacilityMetaDto
import com.android.feature.roombooking.data.remote.dto.RoomListResponse
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import com.android.feature.roombooking.roomDto
import com.android.feature.roombooking.roomListResponse
import com.android.feature.roombooking.slot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot as captureSlot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.http.Query
import java.io.IOException
import java.time.LocalDateTime
import java.util.TimeZone

/**
 * The data layer's two jobs: keep the two short caches honest, and turn a refusal into a sentence.
 *
 * The refusals are where this feature is unusual. A clash on create does **not** arrive as the 409
 * the API doc promises — it arrives as a 400 whose `errors[]` name who holds the room and when, and
 * those sentences are the only thing saying *which* day of a multi-day request clashed. Both shapes
 * are live, so both are pinned here.
 *
 * A fresh repository per test is deliberate: the caches are private, hold the real clock, and JUnit
 * builds a new instance for every method.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomBookingRepositoryImplTest {

    private val api = mockk<RoomBookingApiService>()

    /** Typed as the interface so the `forceRefresh = false` default is the one under test. */
    private val repository: RoomBookingRepository = RoomBookingRepositoryImpl(api, currentUserId = { userId })

    /** The signed-in account, which is also who [bookingDto] says asked. */
    private var userId: String? = "user-1"

    private val systemZone: TimeZone = TimeZone.getDefault()

    @Before
    fun pinZone() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Makassar")) // the outgoing offset

    @After
    fun restoreZone() = TimeZone.setDefault(systemZone)

    // ---------- the query window ----------

    /**
     * The repository calls `getRooms()` with **no arguments at all**, so the whole window lives as
     * Kotlin default parameter values on the interface. Verifying them by name is the only thing
     * standing between a silent default change and a room list that quietly shrinks to ten rows.
     */
    @Test
    fun `the room list is asked for bookable rooms, a hundred at a time, sorted by name`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns Response.success(roomListResponse(roomDto()))

        repository.getBookableRooms()

        coVerify(exactly = 1) { api.getRooms(bookable = true, limit = 100, sortBy = "name", sortOrder = "asc") }
    }

    @Test
    fun `my bookings are asked for mine only, newest first`() = runTest {
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns
            Response.success(bookingListResponse(bookingDto()))

        repository.getMyBookings()

        coVerify(exactly = 1) {
            api.getMyBookings(mine = true, page = 1, limit = 1000, sortBy = "createdAt", sortOrder = "desc")
        }
    }

    /**
     * The rooms read sends no `page`, so it is page one forever — AND-84's shape — and nothing notices
     * there were more than a hundred. Pinned as it stands. The bookings read does page: other people's
     * rows share its list, so the reader's own can sit behind a full first page.
     */
    @Test
    fun `the bookings read carries a page parameter, the rooms read none`() {
        assertEquals(listOf("bookable", "limit", "sortBy", "sortOrder"), queryNames("getRooms"))
        assertEquals(listOf("mine", "page", "limit", "sortBy", "sortOrder"), queryNames("getMyBookings"))
    }

    @Test
    fun `a meta saying there are two hundred and fifty rooms changes nothing`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns Response.success(
            roomListResponse(
                roomDto(id = "room-1"),
                roomDto(id = "room-2"),
                meta = FacilityMetaDto(page = 1, limit = 100, total = 250),
            ),
        )

        val rooms = repository.getBookableRooms().success()

        assertEquals(listOf("room-1", "room-2"), rooms.map { it.id })
        coVerify(exactly = 1) { api.getRooms(any(), any(), any(), any()) }
    }

    // ---------- whose bookings ----------

    /**
     * Core honours `mine` for `manage:facility` alone. Anybody else also gets every approved booking,
     * with who asked and why blanked out, and every booking of a room they are in charge of, in full.
     */
    @Test
    fun `only the reader's own bookings are listed, in the order the server gave`() = runTest {
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns Response.success(
            bookingListResponse(
                bookingDto(id = "redacted", status = "APPROVED", purpose = null, requestedBy = null),
                bookingDto(id = "own-approved", status = "APPROVED"),
                bookingDto(id = "in-charge", requestedBy = other),
                bookingDto(id = "own-rejected", status = "REJECTED"),
                bookingDto(id = "no-id", requestedBy = BookingUserRefDto(name = "Tanpa Id")),
                bookingDto(id = "own-pending"),
            ),
        )

        assertEquals(
            listOf("own-approved", "own-rejected", "own-pending"),
            repository.getMyBookings().success().map { it.id },
        )
    }

    @Test
    fun `a list holding nothing of the reader is empty, not somebody else's`() = runTest {
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns
            Response.success(bookingListResponse(bookingDto(requestedBy = other), bookingDto(id = "b", requestedBy = null)))

        assertEquals(emptyList<String>(), repository.getMyBookings().success().map { it.id })
    }

    @Test
    fun `an own booking behind a page of other people's is still found`() = runTest {
        pages(
            listOf(bookingDto(id = "theirs-1", requestedBy = null), bookingDto(id = "theirs-2", requestedBy = other)),
            listOf(bookingDto(id = "own-old")),
        )

        assertEquals(listOf("own-old"), repository.getMyBookings().success().map { it.id })
        coVerify(exactly = 1) { api.getMyBookings(true, 1, any(), any(), any()) }
        coVerify(exactly = 1) { api.getMyBookings(true, 2, any(), any(), any()) }
        coVerify(exactly = 2) { api.getMyBookings(any(), any(), any(), any(), any()) }
    }

    /** A booking made between two pages pushes the last row of the first one onto the second. */
    @Test
    fun `a booking that arrives on two pages is listed once`() = runTest {
        pages(listOf(bookingDto(id = "own-1"), bookingDto(id = "own-2")), listOf(bookingDto(id = "own-2")))

        assertEquals(listOf("own-1", "own-2"), repository.getMyBookings().success().map { it.id })
    }

    @Test
    fun `a page with nothing on it ends the read, whatever the total says`() = runTest {
        pages(listOf(bookingDto(id = "own-1")), emptyList(), total = 5)

        assertEquals(listOf("own-1"), repository.getMyBookings().success().map { it.id })
        coVerify(exactly = 2) { api.getMyBookings(any(), any(), any(), any(), any()) }
    }

    /** Half a list would hide bookings without a word, and the cache would keep hiding them. */
    @Test
    fun `a later page that fails is an error and is not cached`() = runTest {
        pages(listOf(bookingDto(id = "own-1")), listOf(bookingDto(id = "own-2")))
        coEvery { api.getMyBookings(any(), 2, any(), any(), any()) } returns errorResponse(500, "<html>gateway</html>")

        assertEquals("Terjadi kesalahan: 500", repository.getMyBookings().error().message)

        pages(listOf(bookingDto(id = "own-1")), listOf(bookingDto(id = "own-2")))
        assertEquals(listOf("own-1", "own-2"), repository.getMyBookings().success().map { it.id })
    }

    @Test
    fun `without a known account the read is an error, not an empty list`() = runTest {
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns
            Response.success(bookingListResponse(bookingDto()))
        userId = null

        assertEquals(
            "Gagal memuat data pengguna, peminjaman tidak dapat ditampilkan",
            repository.getMyBookings().error().message,
        )

        userId = "user-1"
        assertEquals(listOf("booking-1"), repository.getMyBookings().success().map { it.id })
    }

    // ---------- the caches ----------

    @Test
    fun `a room list already read is served from memory`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns Response.success(roomListResponse(roomDto()))

        repository.getBookableRooms()
        val second = repository.getBookableRooms().success()

        coVerify(exactly = 1) { api.getRooms(any(), any(), any(), any()) }
        assertEquals(listOf("room-1"), second.map { it.id })
    }

    @Test
    fun `pulling to refresh goes past the cache`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns Response.success(roomListResponse(roomDto()))

        repository.getBookableRooms()
        repository.getBookableRooms(forceRefresh = true)

        coVerify(exactly = 2) { api.getRooms(any(), any(), any(), any()) }
    }

    @Test
    fun `the bookings list caches and refreshes the same way`() = runTest {
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns
            Response.success(bookingListResponse(bookingDto()))

        repository.getMyBookings()
        repository.getMyBookings()
        coVerify(exactly = 1) { api.getMyBookings(any(), any(), any(), any(), any()) }

        repository.getMyBookings(forceRefresh = true)
        coVerify(exactly = 2) { api.getMyBookings(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `a refused read is not cached, so a retry actually retries`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns errorResponse(500, "<html>gateway</html>")
        repository.getBookableRooms().error()

        coEvery { api.getRooms(any(), any(), any(), any()) } returns Response.success(roomListResponse(roomDto()))

        assertEquals(listOf("room-1"), repository.getBookableRooms().success().map { it.id })
        coVerify(exactly = 2) { api.getRooms(any(), any(), any(), any()) }
    }

    /**
     * A create invalidates the bookings cache so the new PENDING row shows up, and deliberately
     * leaves the rooms cache alone — the room list did not change, and the create form reads it.
     */
    @Test
    fun `creating a booking drops the bookings cache but keeps the rooms one`() = runTest {
        primeBothCaches()
        coEvery { api.createBooking(any()) } returns Response.success(bookingListResponse(bookingDto()))

        repository.createBooking("room-1", "Rapat OSIS", listOf(slot()))

        repository.getMyBookings()
        coVerify(exactly = 2) { api.getMyBookings(any(), any(), any(), any(), any()) }

        repository.getBookableRooms()
        coVerify(exactly = 1) { api.getRooms(any(), any(), any(), any()) }
    }

    @Test
    fun `cancelling a booking drops the bookings cache but keeps the rooms one`() = runTest {
        primeBothCaches()
        coEvery { api.performAction(any(), any()) } returns
            Response.success(BookingActionResponse(success = true, result = bookingDto(status = "CANCELLED")))

        repository.cancelBooking("booking-1")

        repository.getMyBookings()
        coVerify(exactly = 2) { api.getMyBookings(any(), any(), any(), any(), any()) }

        repository.getBookableRooms()
        coVerify(exactly = 1) { api.getRooms(any(), any(), any(), any()) }
    }

    // ---------- retry ----------

    /**
     * The two reads retry three times on a dropped connection; inside `runTest` the backoff `delay`
     * is virtual, so the third attempt costs no wall-clock at all.
     */
    @Test
    fun `two dropped connections still leave a third attempt to succeed on`() = runTest {
        var attempts = 0
        coEvery { api.getRooms(any(), any(), any(), any()) } answers {
            attempts++
            if (attempts < 3) throw IOException("unreachable") else Response.success(roomListResponse(roomDto()))
        }

        assertEquals(listOf("room-1"), repository.getBookableRooms().success().map { it.id })
        assertEquals(3, attempts)
    }

    @Test
    fun `a connection that never comes back gives up after exactly three attempts`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } throws IOException("unreachable")

        assertEquals("Masalah koneksi internet", repository.getBookableRooms().error().message)
        coVerify(exactly = 3) { api.getRooms(any(), any(), any(), any()) }
    }

    /** `retryWithBackoff` catches `IOException` alone, so a server that answers 500 is asked once. */
    @Test
    fun `a five hundred is not a network drop and is asked only once`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns errorResponse(500, "<html>gateway</html>")

        assertEquals("Terjadi kesalahan: 500", repository.getBookableRooms().error().message)
        coVerify(exactly = 1) { api.getRooms(any(), any(), any(), any()) }
    }

    /** A POST must never be blindly re-sent: retrying it would risk a duplicate booking. */
    @Test
    fun `a create is never retried`() = runTest {
        coEvery { api.createBooking(any()) } throws IOException("unreachable")

        assertEquals(
            "Masalah koneksi internet",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
        coVerify(exactly = 1) { api.createBooking(any()) }
    }

    // ---------- reads: the failure ladder ----------

    @Test
    fun `a refused read reaches the reader as Core's own copy, code attached`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns errorResponse(
            code = 401,
            body = envelope("_root" to ("E-100003" to "Unable to authenticate you.")),
        )

        assertEquals(
            ApiError.withCode("Unable to authenticate you.", "E-100003"),
            repository.getBookableRooms().error().message,
        )
    }

    @Test
    fun `a refused bookings read says the same`() = runTest {
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns errorResponse(
            code = 403,
            body = envelope("_root" to ("E-100011" to "Akses ditolak")),
        )

        assertEquals(
            ApiError.withCode("Akses ditolak", "E-100011"),
            repository.getMyBookings().error().message,
        )
    }

    @Test
    fun `a two hundred with no body at all is not an empty list`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns Response.success<RoomListResponse>(null)
        assertEquals("Data tidak ditemukan", repository.getBookableRooms().error().message)

        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns Response.success<BookingListResponse>(null)
        assertEquals("Data tidak ditemukan", repository.getMyBookings().error().message)
    }

    @Test
    fun `a two hundred the server itself calls a failure is one`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns
            Response.success(roomListResponse(success = false, message = "Gagal memuat ruangan"))
        assertEquals("Gagal memuat ruangan", repository.getBookableRooms().error().message)

        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns
            Response.success(bookingListResponse(success = false, message = null))
        assertEquals("Terjadi kesalahan tidak terduga", repository.getMyBookings().error().message)
    }

    @Test
    fun `a thrown HTTP failure reads as a server error and a thrown anything else says its own piece`() = runTest {
        coEvery { api.getRooms(any(), any(), any(), any()) } throws
            HttpException(errorResponse<Unit>(503, "unavailable"))
        assertEquals("Terjadi kesalahan server", repository.getBookableRooms().error().message)

        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.getMyBookings().error().message)

        coEvery { api.getRooms(any(), any(), any(), any()) } throws NullPointerException()
        assertEquals("Terjadi kesalahan tidak terduga", repository.getBookableRooms().error().message)
    }

    @Test
    fun `the bookings read reports the very same failures the rooms read does`() = runTest {
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } throws IOException("unreachable")
        assertEquals("Masalah koneksi internet", repository.getMyBookings().error().message)
        coVerify(exactly = 3) { api.getMyBookings(any(), any(), any(), any(), any()) }

        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } throws
            HttpException(errorResponse<Unit>(503, "unavailable"))
        assertEquals("Terjadi kesalahan server", repository.getMyBookings().error().message)

        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } throws NullPointerException()
        assertEquals("Terjadi kesalahan tidak terduga", repository.getMyBookings().error().message)
    }

    /**
     * `httpError` is the bare-status fallback, with no envelope behind it. Nothing in this feature
     * calls it — every call site reaches for `httpErrorWithDetail` instead, which keeps the server's
     * own copy and its registry code — so this test is its only caller, and pins what it would say.
     */
    @Test
    fun `the bare status fallback is a sentence, not a number on its own`() {
        assertEquals("Terjadi kesalahan: 500", RoomBookingErrors.httpError(500))
        assertEquals("Terjadi kesalahan: 404", RoomBookingErrors.httpError(404))
    }

    // ---------- create ----------

    @Test
    fun `a create sends the room, the purpose and one serialised slot per day`() = runTest {
        val request = captureSlot<CreateBookingRequest>()
        coEvery { api.createBooking(capture(request)) } returns
            Response.success(bookingListResponse(bookingDto(), bookingDto(id = "booking-2")))

        val created = repository.createBooking(
            roomId = "room-7",
            purpose = "Rapat OSIS",
            slots = listOf(
                slot(LocalDateTime.of(2026, 8, 3, 8, 0), LocalDateTime.of(2026, 8, 3, 10, 0)),
                slot(LocalDateTime.of(2026, 8, 4, 8, 0), LocalDateTime.of(2026, 8, 4, 10, 0)),
            ),
        ).success()

        assertEquals("room-7", request.captured.roomId)
        assertEquals("Rapat OSIS", request.captured.purpose)
        assertEquals(
            listOf("2026-08-03T08:00:00+08:00", "2026-08-04T08:00:00+08:00"),
            request.captured.slots.map { it.startAt },
        )
        assertEquals(listOf("booking-1", "booking-2"), created.map { it.id })
    }

    /** Nothing to book is caught before a request leaves the device. */
    @Test
    fun `a create with no slots is refused without asking the server`() = runTest {
        assertEquals(
            "Rentang tanggal tidak valid",
            repository.createBooking("room-1", "Rapat", emptyList()).error().message,
        )
        coVerify(exactly = 0) { api.createBooking(any()) }
    }

    @Test
    fun `a two hundred and one is accepted just as a two hundred is`() = runTest {
        coEvery { api.createBooking(any()) } returns Response.success(201, bookingListResponse(bookingDto()))

        assertEquals(
            listOf("booking-1"),
            repository.createBooking("room-1", "Rapat", listOf(slot())).success().map { it.id },
        )
    }

    @Test
    fun `an account without the permission is told so, not shown a status code`() = runTest {
        coEvery { api.createBooking(any()) } returns errorResponse(403, envelope("_root" to ("E-100011" to "Forbidden")))

        assertEquals(
            "Kamu tidak punya akses untuk meminjam ruangan",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    /**
     * The asymmetry worth pinning: create and cancel answer a 401 with the feature's own
     * "session expired" copy, while the two reads hand back Core's message and registry code. Both
     * are deliberate — the reads can show a stale list under a banner, a write cannot.
     */
    @Test
    fun `a write meeting a dead session says so in the feature's own words`() = runTest {
        coEvery { api.createBooking(any()) } returns
            errorResponse(401, envelope("_root" to ("E-100003" to "Unable to authenticate you.")))
        assertEquals(
            "Sesi telah berakhir, silakan login kembali",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )

        coEvery { api.performAction(any(), any()) } returns
            errorResponse(401, envelope("_root" to ("E-100003" to "Unable to authenticate you.")))
        assertEquals(
            "Sesi telah berakhir, silakan login kembali",
            repository.cancelBooking("booking-1").error().message,
        )
    }

    @Test
    fun `a room that no longer exists reads as not found`() = runTest {
        coEvery { api.createBooking(any()) } returns errorResponse(404, "")

        assertEquals(
            "Data tidak ditemukan",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    /** The documented shape. It still exists, and it can say nothing about which day clashed. */
    @Test
    fun `a 409 with nothing in errors is the generic clash message`() = runTest {
        coEvery { api.createBooking(any()) } returns
            errorResponse(409, """{ "success": false, "message": "Conflict" }""")

        assertEquals(
            "Jadwal bentrok dengan peminjaman yang sudah disetujui. Pilih waktu lain.",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    /**
     * The shape the server actually sends. The `_root` sentence already names who holds the room and
     * when, so it is shown verbatim rather than replaced by copy that knows less.
     */
    @Test
    fun `a 400 clash is shown in the server's own words, with its registry code`() = runTest {
        coEvery { api.createBooking(any()) } returns errorResponse(
            code = 400,
            body = envelope(
                "_root" to ("E-620004" to "Andi sudah memesan ruang pada 5 Agustus 2026, pukul 08.00-10.00"),
            ),
        )

        assertEquals(
            "Andi sudah memesan ruang pada 5 Agustus 2026, pukul 08.00-10.00 (E-620004)",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    /**
     * The request is all-or-nothing, so listing every clashing day would run off a toast without
     * changing what the reader can do. One sentence plus a count instead.
     */
    @Test
    fun `three clashing days collapse to the first one and a count`() = runTest {
        coEvery { api.createBooking(any()) } returns errorResponse(
            code = 400,
            body = envelope(
                "_root" to ("E-620004" to "Andi sudah memesan ruang pada 5 Agustus 2026"),
                "_root" to ("E-620004" to "Budi sudah memesan ruang pada 6 Agustus 2026"),
                "_root" to ("E-620004" to "Citra sudah memesan ruang pada 7 Agustus 2026"),
            ),
        )

        assertEquals(
            "Andi sudah memesan ruang pada 5 Agustus 2026 (E-620004) (dan 2 hari lain juga bentrok)",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    /**
     * The per-field siblings the server sends alongside a clash only restate it. With no `_root` at
     * all the ladder falls through to Core's renderer rather than inventing a clash message.
     */
    @Test
    fun `a 400 carrying only field errors falls back to Core's rendering of them`() = runTest {
        coEvery { api.createBooking(any()) } returns errorResponse(
            code = 400,
            body = envelope("startTime" to ("E-620005" to "Jam mulai bentrok")),
        )

        assertEquals(
            "Jam mulai bentrok (E-620005)",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    @Test
    fun `a create refused with nothing to say falls back to the status`() = runTest {
        coEvery { api.createBooking(any()) } returns errorResponse(500, "<html>gateway</html>")

        assertEquals(
            "Terjadi kesalahan: 500",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    /**
     * Create branches on the status code alone: it never reads `success`, and a 200 with no body is
     * an empty success rather than a refusal. Pinned as it is — the screen navigates away on it, and
     * the invalidated cache means the next read shows what the server really has.
     */
    @Test
    fun `a two hundred with no bookings in it is still a success`() = runTest {
        coEvery { api.createBooking(any()) } returns Response.success<BookingListResponse>(null)

        val result = repository.createBooking("room-1", "Rapat", listOf(slot()))

        assertTrue(result is Resource.Success)
        assertEquals(emptyList<Any>(), result.data)
    }

    @Test
    fun `a create meeting a thrown HTTP failure or anything else still says something`() = runTest {
        coEvery { api.createBooking(any()) } throws HttpException(errorResponse<Unit>(503, "unavailable"))
        assertEquals(
            "Terjadi kesalahan server",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )

        coEvery { api.createBooking(any()) } throws IllegalStateException("gson blew up")
        assertEquals(
            "gson blew up",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )

        coEvery { api.createBooking(any()) } throws NullPointerException()
        assertEquals(
            "Terjadi kesalahan tidak terduga",
            repository.createBooking("room-1", "Rapat", listOf(slot())).error().message,
        )
    }

    // ---------- cancel ----------

    @Test
    fun `a cancel posts the cancel action against that booking`() = runTest {
        val request = captureSlot<BookingActionRequest>()
        coEvery { api.performAction("booking-9", capture(request)) } returns
            Response.success(BookingActionResponse(success = true, result = bookingDto(status = "CANCELLED")))

        val cancelled = repository.cancelBooking("booking-9").success()

        assertEquals("cancel", request.captured.action)
        assertNull(request.captured.reviewNote)
        assertEquals("booking-1", cancelled.id)
    }

    /**
     * A booking already approved, rejected or cancelled cannot be cancelled — and the client never
     * checks, because `canCancel` reads `status` while the window may long have passed. The refusal
     * is a 400, and this is the sentence the reader gets for it.
     */
    @Test
    fun `a booking that cannot be cancelled says exactly that`() = runTest {
        coEvery { api.performAction(any(), any()) } returns
            errorResponse(400, envelope("_root" to ("E-620010" to "Invalid action")))

        assertEquals("Peminjaman ini tidak bisa dibatalkan", repository.cancelBooking("booking-1").error().message)
    }

    @Test
    fun `a booking that is gone reads as not found, and anything else as Core's copy`() = runTest {
        coEvery { api.performAction(any(), any()) } returns errorResponse(404, "")
        assertEquals("Data tidak ditemukan", repository.cancelBooking("booking-1").error().message)

        coEvery { api.performAction(any(), any()) } returns
            errorResponse(422, envelope("_root" to ("E-620011" to "Tidak dapat diproses")))
        assertEquals(
            ApiError.withCode("Tidak dapat diproses", "E-620011"),
            repository.cancelBooking("booking-1").error().message,
        )
    }

    /** Four ways a 200 can carry nothing usable. Each reports rather than showing a blank sheet. */
    @Test
    fun `a cancel that answers two hundred but says nothing usable is reported`() = runTest {
        coEvery { api.performAction(any(), any()) } returns Response.success<BookingActionResponse>(null)
        assertEquals("Data tidak ditemukan", repository.cancelBooking("booking-1").error().message)

        coEvery { api.performAction(any(), any()) } returns
            Response.success(BookingActionResponse(success = false, message = "Gagal membatalkan"))
        assertEquals("Gagal membatalkan", repository.cancelBooking("booking-1").error().message)

        coEvery { api.performAction(any(), any()) } returns
            Response.success(BookingActionResponse(success = false, message = null))
        assertEquals("Terjadi kesalahan tidak terduga", repository.cancelBooking("booking-1").error().message)

        coEvery { api.performAction(any(), any()) } returns
            Response.success(BookingActionResponse(success = true, result = null))
        assertEquals("Data tidak ditemukan", repository.cancelBooking("booking-1").error().message)

        // A result the mapper refuses — here a start it cannot read — must not read as a cancel.
        coEvery { api.performAction(any(), any()) } returns
            Response.success(BookingActionResponse(success = true, result = bookingDto(startAt = "2026-08-03")))
        assertEquals("Terjadi kesalahan tidak terduga", repository.cancelBooking("booking-1").error().message)
    }

    @Test
    fun `a cancel meeting a dropped connection, an HTTP failure or anything else says something`() = runTest {
        coEvery { api.performAction(any(), any()) } throws IOException("unreachable")
        assertEquals("Masalah koneksi internet", repository.cancelBooking("booking-1").error().message)

        coEvery { api.performAction(any(), any()) } throws HttpException(errorResponse<Unit>(503, "unavailable"))
        assertEquals("Terjadi kesalahan server", repository.cancelBooking("booking-1").error().message)

        coEvery { api.performAction(any(), any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.cancelBooking("booking-1").error().message)

        coEvery { api.performAction(any(), any()) } throws NullPointerException()
        assertEquals("Terjadi kesalahan tidak terduga", repository.cancelBooking("booking-1").error().message)
    }

    // ---------- helpers ----------

    private val other = BookingUserRefDto(id = "user-2", name = "Pemohon Lain")

    private fun pages(vararg pages: List<BookingDto>, total: Int = pages.sumOf { it.size }) {
        pages.forEachIndexed { index, rows ->
            coEvery { api.getMyBookings(any(), index + 1, any(), any(), any()) } returns Response.success(
                bookingListResponse(*rows.toTypedArray(), meta = FacilityMetaDto(page = index + 1, total = total)),
            )
        }
    }

    private suspend fun primeBothCaches() {
        coEvery { api.getRooms(any(), any(), any(), any()) } returns Response.success(roomListResponse(roomDto()))
        coEvery { api.getMyBookings(any(), any(), any(), any(), any()) } returns
            Response.success(bookingListResponse(bookingDto()))
        repository.getBookableRooms()
        repository.getMyBookings()
    }

    private fun <T> Resource<T>.success(): T = (this as Resource.Success).data!!

    private fun <T> Resource<T>.error(): Resource.Error<T> = this as Resource.Error<T>

    private fun <T> errorResponse(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    /** `field to (code to message)` per entry, in the order the server would send them. */
    private fun envelope(vararg entries: Pair<String, Pair<String, String>>): String {
        val rows = entries.joinToString(",") { (field, codeAndMessage) ->
            val (code, message) = codeAndMessage
            """{ "code": "$code", "field": "$field", "message": "$message" }"""
        }
        return """{ "success": false, "message": "Request failed", "errors": [$rows] }"""
    }

    /** The `@Query` names the interface declares, in declaration order. */
    private fun queryNames(methodName: String): List<String> =
        RoomBookingApiService::class.java.methods
            .single { it.name == methodName && !it.isSynthetic }
            .parameterAnnotations
            .flatMap { annotations -> annotations.filterIsInstance<Query>() }
            .map { it.value }
}
