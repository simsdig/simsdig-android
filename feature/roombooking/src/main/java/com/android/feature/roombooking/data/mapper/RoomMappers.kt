package com.android.feature.roombooking.data.mapper

import com.android.core.common.Constant
import com.android.feature.roombooking.data.remote.dto.BookingDto
import com.android.feature.roombooking.data.remote.dto.BookingListResponse
import com.android.feature.roombooking.data.remote.dto.BookingSlotDto
import com.android.feature.roombooking.data.remote.dto.RoomDto
import com.android.feature.roombooking.data.remote.dto.RoomListResponse
import com.android.feature.roombooking.domain.model.BookingDisplayStatus
import com.android.feature.roombooking.domain.model.BookingSlot
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.model.RoomType
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object RoomMappers {

    // ---------- Rooms ----------

    fun toRoomList(response: RoomListResponse): List<Room> =
        response.result.orEmpty().mapNotNull { it.toDomainOrNull() }

    /** Drops rows without an id or name — everything downstream can assume both exist. */
    private fun RoomDto.toDomainOrNull(): Room? {
        val roomId = id ?: return null
        val roomName = name?.takeIf { it.isNotBlank() } ?: return null
        return Room(
            id = roomId,
            name = roomName,
            type = RoomType.fromApiKey(type),
            code = code?.takeIf { it.isNotBlank() },
            floor = floor,
            capacity = capacity,
            imageUrl = image?.takeIf { it.isNotBlank() }?.let { Constant.getAssetUrl(it) },
            buildingName = building?.name?.takeIf { it.isNotBlank() },
            locationName = building?.location?.name?.takeIf { it.isNotBlank() },
        )
    }

    // ---------- Bookings ----------

    fun toBookingList(response: BookingListResponse): List<RoomBooking> =
        response.result.orEmpty().mapNotNull { it.toDomainOrNull() }

    fun toBooking(dto: BookingDto): RoomBooking? = dto.toDomainOrNull()

    /** Serialises a requested slot as ISO-8601 with the device's offset (`2026-08-03T08:00:00+08:00`). */
    fun toSlotDto(slot: BookingSlot): BookingSlotDto = BookingSlotDto(
        startAt = toIsoOffset(slot.startAt),
        endAt = toIsoOffset(slot.endAt),
    )

    private fun toIsoOffset(dateTime: LocalDateTime): String =
        dateTime.atZone(ZoneId.systemDefault())
            .toOffsetDateTime()
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    /** Drops rows without an id or parseable start/end. */
    private fun BookingDto.toDomainOrNull(): RoomBooking? {
        val bookingId = id ?: return null
        val start = parseDateTime(startAt) ?: return null
        val end = parseDateTime(endAt) ?: return null
        return RoomBooking(
            id = bookingId,
            roomId = roomId ?: room?.id.orEmpty(),
            roomName = room?.name?.takeIf { it.isNotBlank() } ?: "Ruangan",
            purpose = purpose?.takeIf { it.isNotBlank() } ?: "-",
            startAt = start,
            endAt = end,
            status = BookingStatus.fromApiKey(status),
            displayStatus = BookingDisplayStatus.fromApiKey(displayStatus),
            reviewNote = reviewNote?.takeIf { it.isNotBlank() },
            requestedByName = requestedBy?.name?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Accepts an ISO date-time with offset/zone (`2026-07-21T08:00:00Z` / `+07:00`) — converted to
     * the device's local time — or a plain local date-time; returns null on anything unparseable.
     */
    private fun parseDateTime(raw: String?): LocalDateTime? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < 16) return null
        return try {
            OffsetDateTime.parse(trimmed).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(trimmed.take(19))
            } catch (_: Exception) {
                null
            }
        }
    }
}
