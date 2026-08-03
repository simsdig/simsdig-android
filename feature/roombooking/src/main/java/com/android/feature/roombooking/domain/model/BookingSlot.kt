package com.android.feature.roombooking.domain.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * One requested reservation window. The API takes an array of these and turns each into its own
 * PENDING booking, so a multi-day request is N independent bookings rather than one long one —
 * the room stays free overnight and each day can be cancelled on its own.
 */
data class BookingSlot(
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
)

/** Slots the API accepts in a single create request (`slots` is capped at 366 server-side). */
const val MAX_BOOKING_SLOTS = 366

/**
 * Expands an inclusive date range into one slot per day, every day reusing the same clock window
 * (mirrors the web/iOS `buildSlots`). Returns empty when the range is inverted.
 */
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
