package com.android.feature.roombooking.domain.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * A multi-day request is N independent PENDING bookings, so the room stays free overnight and each day
 * cancels on its own.
 */
data class BookingSlot(
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
)

/** `slots` is capped at 366 server-side. */
const val MAX_BOOKING_SLOTS = 366

fun buildBookingSlots(
    startDate: LocalDate,
    endDate: LocalDate,
    startTime: LocalTime,
    endTime: LocalTime,
): List<BookingSlot> {
    if (endDate.isBefore(startDate)) return emptyList()
    return generateSequence(startDate) { it.plusDays(1) }
        .takeWhile { !it.isAfter(endDate) }
        .map { day ->
            BookingSlot(
                startAt = LocalDateTime.of(day, startTime),
                endAt = LocalDateTime.of(day, endTime),
            )
        }
        .toList()
}
