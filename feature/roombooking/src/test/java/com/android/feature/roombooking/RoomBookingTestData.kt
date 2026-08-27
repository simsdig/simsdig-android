package com.android.feature.roombooking

import com.android.core.common.Resource
import com.android.feature.roombooking.data.remote.dto.BookingDto
import com.android.feature.roombooking.data.remote.dto.BookingListResponse
import com.android.feature.roombooking.data.remote.dto.BookingRoomRefDto
import com.android.feature.roombooking.data.remote.dto.BookingUserRefDto
import com.android.feature.roombooking.data.remote.dto.BuildingRefDto
import com.android.feature.roombooking.data.remote.dto.FacilityMetaDto
import com.android.feature.roombooking.data.remote.dto.LocationRefDto
import com.android.feature.roombooking.data.remote.dto.RoomDto
import com.android.feature.roombooking.data.remote.dto.RoomListResponse
import com.android.feature.roombooking.domain.model.BookingDisplayStatus
import com.android.feature.roombooking.domain.model.BookingSlot
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.model.RoomType
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.time.LocalDateTime

/**
 * Collects everything an effect flow emits from now on.
 *
 * Both effect channels in this feature are `Channel.BUFFERED`, so nothing is dropped while no
 * collector is attached yet — but a test that asserts an *order* still needs one list holding both
 * effects, and the collector has to be unconfined or the emission and the assertion never meet
 * inside a single `advanceUntilIdle()`. Follows the `FakeJadwalRepository` precedent.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

// ---------- Domain builders ----------

fun room(
    id: String = "room-1",
    name: String = "Aula Serbaguna",
    type: RoomType = RoomType.SUPPORTING_ROOM,
    code: String? = "R-101",
    floor: Int? = 1,
    capacity: Int? = 40,
    imageUrl: String? = null,
    buildingName: String? = "Gedung A",
    locationName: String? = "Kampus Utama",
) = Room(
    id = id,
    name = name,
    type = type,
    code = code,
    floor = floor,
    capacity = capacity,
    imageUrl = imageUrl,
    buildingName = buildingName,
    locationName = locationName,
)

fun booking(
    id: String = "booking-1",
    roomId: String = "room-1",
    roomName: String = "Aula Serbaguna",
    purpose: String = "Rapat OSIS",
    startAt: LocalDateTime = LocalDateTime.of(2026, 8, 3, 8, 0),
    endAt: LocalDateTime = LocalDateTime.of(2026, 8, 3, 10, 0),
    status: BookingStatus = BookingStatus.PENDING,
    displayStatus: BookingDisplayStatus = BookingDisplayStatus.PENDING,
    reviewNote: String? = null,
    requestedByName: String? = "Fauzan",
) = RoomBooking(
    id = id,
    roomId = roomId,
    roomName = roomName,
    purpose = purpose,
    startAt = startAt,
    endAt = endAt,
    status = status,
    displayStatus = displayStatus,
    reviewNote = reviewNote,
    requestedByName = requestedByName,
)

fun slot(
    startAt: LocalDateTime = LocalDateTime.of(2026, 8, 3, 8, 0),
    endAt: LocalDateTime = LocalDateTime.of(2026, 8, 3, 10, 0),
) = BookingSlot(startAt = startAt, endAt = endAt)

// ---------- DTO builders ----------

fun roomDto(
    id: String? = "room-1",
    name: String? = "Aula Serbaguna",
    type: String? = "SUPPORTING_ROOM",
    code: String? = "R-101",
    floor: Int? = 1,
    capacity: Int? = 40,
    image: String? = null,
    building: BuildingRefDto? = buildingRefDto(),
) = RoomDto(
    id = id,
    buildingId = building?.id,
    type = type,
    code = code,
    name = name,
    floor = floor,
    capacity = capacity,
    isBookable = true,
    image = image,
    building = building,
)

fun buildingRefDto(
    id: String? = "building-1",
    name: String? = "Gedung A",
    location: LocationRefDto? = LocationRefDto(id = "loc-1", name = "Kampus Utama"),
) = BuildingRefDto(id = id, name = name, location = location)

fun bookingDto(
    id: String? = "booking-1",
    roomId: String? = "room-1",
    purpose: String? = "Rapat OSIS",
    startAt: String? = "2026-08-03T08:00:00+08:00",
    endAt: String? = "2026-08-03T10:00:00+08:00",
    status: String? = "PENDING",
    displayStatus: String? = "PENDING",
    reviewNote: String? = null,
    room: BookingRoomRefDto? = BookingRoomRefDto(id = "room-1", name = "Aula Serbaguna"),
    requestedBy: BookingUserRefDto? = BookingUserRefDto(id = "user-1", name = "Fauzan"),
) = BookingDto(
    id = id,
    roomId = roomId,
    purpose = purpose,
    startAt = startAt,
    endAt = endAt,
    status = status,
    displayStatus = displayStatus,
    reviewNote = reviewNote,
    room = room,
    requestedBy = requestedBy,
    reviewedBy = null,
)

fun roomListResponse(
    vararg rooms: RoomDto,
    success: Boolean? = true,
    message: String? = null,
    meta: FacilityMetaDto? = null,
) = RoomListResponse(success = success, message = message, meta = meta, result = rooms.toList())

fun bookingListResponse(
    vararg bookings: BookingDto,
    success: Boolean? = true,
    message: String? = null,
    meta: FacilityMetaDto? = null,
) = BookingListResponse(success = success, message = message, meta = meta, result = bookings.toList())

// ---------- The fake repository ----------

/**
 * Hand-written rather than mocked, following the `FakeJadwalRepository` precedent: *what reached the
 * repository* is half of what these tests assert — the `forceRefresh` flag each tab sends, the slots
 * a multi-day request expands into — so the recorded calls matter as much as the answers.
 *
 * The gates exist because "in flight" is a state the screen renders: `loadingRooms`, `submitting`
 * and `cancelling` are only observable while a call has not answered yet.
 */
class FakeRoomBookingRepository : RoomBookingRepository {

    var roomsResult: Resource<List<Room>> = Resource.Success(listOf(room()))
    var bookingsResult: Resource<List<RoomBooking>> = Resource.Success(listOf(booking()))
    var createResult: Resource<List<RoomBooking>> = Resource.Success(listOf(booking()))
    var cancelResult: Resource<RoomBooking> = Resource.Success(booking(status = BookingStatus.CANCELLED))

    /** The `forceRefresh` value of every read, in order. */
    val roomsCalls = mutableListOf<Boolean>()
    val bookingsCalls = mutableListOf<Boolean>()
    val createCalls = mutableListOf<CreateCall>()
    val cancelCalls = mutableListOf<String>()

    /** Complete a gate to let the matching call return; leave it pending to hold the call open. */
    var roomsGate: CompletableDeferred<Unit>? = null
    var createGate: CompletableDeferred<Unit>? = null
    var cancelGate: CompletableDeferred<Unit>? = null

    data class CreateCall(val roomId: String, val purpose: String, val slots: List<BookingSlot>)

    override suspend fun getBookableRooms(forceRefresh: Boolean): Resource<List<Room>> {
        roomsCalls += forceRefresh
        roomsGate?.await()
        return roomsResult
    }

    override suspend fun getMyBookings(forceRefresh: Boolean): Resource<List<RoomBooking>> {
        bookingsCalls += forceRefresh
        return bookingsResult
    }

    override suspend fun createBooking(
        roomId: String,
        purpose: String,
        slots: List<BookingSlot>,
    ): Resource<List<RoomBooking>> {
        createCalls += CreateCall(roomId, purpose, slots)
        createGate?.await()
        return createResult
    }

    override suspend fun cancelBooking(bookingId: String): Resource<RoomBooking> {
        cancelCalls += bookingId
        cancelGate?.await()
        return cancelResult
    }
}
