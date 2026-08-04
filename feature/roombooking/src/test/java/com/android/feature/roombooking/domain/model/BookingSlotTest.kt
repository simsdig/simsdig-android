package com.android.feature.roombooking.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The API creates one PENDING booking per slot, so a multi-day range has to arrive as one slot per
 * day (AND-88). Sending a single (startDate 08:00 → endDate 10:00) window instead reserves the room
 * continuously through every night in between and collapses the request into one uncancellable row.
 */
class BookingSlotTest {

    private val eight = LocalTime.of(8, 0)
    private val ten = LocalTime.of(10, 0)

    @Test
    fun `a five-day range becomes one slot per day, all sharing the clock window`() {
        val slots = buildBookingSlots(
            startDate = LocalDate.of(2026, 8, 3),
            endDate = LocalDate.of(2026, 8, 7),
            startTime = eight,
            endTime = ten,
        )

        assertEquals(5, slots.size)
        assertEquals(LocalDateTime.of(2026, 8, 3, 8, 0), slots.first().startAt)
        assertEquals(LocalDateTime.of(2026, 8, 3, 10, 0), slots.first().endAt)
        assertEquals(LocalDateTime.of(2026, 8, 7, 8, 0), slots.last().startAt)
        assertEquals(LocalDateTime.of(2026, 8, 7, 10, 0), slots.last().endAt)
        // No slot may straddle a night — that was the bug.
        assertTrue(slots.all { it.startAt.toLocalDate() == it.endAt.toLocalDate() })
    }

    @Test
    fun `a same-day range is a single slot`() {
        val slots = buildBookingSlots(
            startDate = LocalDate.of(2026, 8, 3),
            endDate = LocalDate.of(2026, 8, 3),
            startTime = eight,
            endTime = ten,
        )

        assertEquals(1, slots.size)
        assertEquals(LocalDateTime.of(2026, 8, 3, 8, 0), slots.single().startAt)
        assertEquals(LocalDateTime.of(2026, 8, 3, 10, 0), slots.single().endAt)
    }

    @Test
    fun `a range spanning a month boundary keeps counting days`() {
        val slots = buildBookingSlots(
            startDate = LocalDate.of(2026, 8, 30),
            endDate = LocalDate.of(2026, 9, 2),
            startTime = eight,
            endTime = ten,
        )

        assertEquals(4, slots.size)
        assertEquals(
            listOf(
                LocalDate.of(2026, 8, 30),
                LocalDate.of(2026, 8, 31),
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 2),
            ),
            slots.map { it.startAt.toLocalDate() },
        )
    }

    @Test
    fun `an inverted range yields nothing to send`() {
        val slots = buildBookingSlots(
            startDate = LocalDate.of(2026, 8, 7),
            endDate = LocalDate.of(2026, 8, 3),
            startTime = eight,
            endTime = ten,
        )

        assertTrue(slots.isEmpty())
    }

    @Test
    fun `a full year stays within the API's slot cap`() {
        val start = LocalDate.of(2026, 8, 4)
        val slots = buildBookingSlots(
            startDate = start,
            endDate = start.plusDays(MAX_BOOKING_SLOTS - 1L),
            startTime = eight,
            endTime = ten,
        )

        assertEquals(MAX_BOOKING_SLOTS, slots.size)
    }
}
