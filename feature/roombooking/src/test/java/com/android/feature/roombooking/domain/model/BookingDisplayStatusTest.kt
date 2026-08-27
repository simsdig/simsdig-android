package com.android.feature.roombooking.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The pill on every booking card. `displayStatus` is read straight off the wire — nothing in this
 * module derives it, and nothing compares `endAt` to the clock — so whatever the server sends is
 * what the reader sees, including three values (`ONGOING`, `COMPLETED`, `EXPIRED`) that the status
 * chips on the same screen have no equivalent for.
 */
class BookingDisplayStatusTest {

    @Test
    fun `every display status the server sends is recognised`() {
        assertEquals(BookingDisplayStatus.PENDING, BookingDisplayStatus.fromApiKey("PENDING"))
        assertEquals(BookingDisplayStatus.APPROVED, BookingDisplayStatus.fromApiKey("APPROVED"))
        assertEquals(BookingDisplayStatus.ONGOING, BookingDisplayStatus.fromApiKey("ONGOING"))
        assertEquals(BookingDisplayStatus.COMPLETED, BookingDisplayStatus.fromApiKey("COMPLETED"))
        assertEquals(BookingDisplayStatus.EXPIRED, BookingDisplayStatus.fromApiKey("EXPIRED"))
        assertEquals(BookingDisplayStatus.REJECTED, BookingDisplayStatus.fromApiKey("REJECTED"))
        assertEquals(BookingDisplayStatus.CANCELLED, BookingDisplayStatus.fromApiKey("CANCELLED"))
    }

    @Test
    fun `case and padding do not cost a booking its pill`() {
        assertEquals(BookingDisplayStatus.ONGOING, BookingDisplayStatus.fromApiKey("ongoing"))
        assertEquals(BookingDisplayStatus.ONGOING, BookingDisplayStatus.fromApiKey("OnGoing"))
        assertEquals(BookingDisplayStatus.COMPLETED, BookingDisplayStatus.fromApiKey("  completed  "))
        assertEquals(BookingDisplayStatus.EXPIRED, BookingDisplayStatus.fromApiKey("\tEXPIRED\n"))
    }

    /**
     * A value this client has never heard of has to render *something*. It lands on UNKNOWN, whose
     * label is a dash — a quiet pill rather than a crash or an empty box, so a status the backend
     * adds next quarter does not take the whole list down with it.
     */
    @Test
    fun `an unknown or missing display status becomes a dash, not a crash`() {
        assertEquals(BookingDisplayStatus.UNKNOWN, BookingDisplayStatus.fromApiKey(null))
        assertEquals(BookingDisplayStatus.UNKNOWN, BookingDisplayStatus.fromApiKey(""))
        assertEquals(BookingDisplayStatus.UNKNOWN, BookingDisplayStatus.fromApiKey("   "))
        assertEquals(BookingDisplayStatus.UNKNOWN, BookingDisplayStatus.fromApiKey("AWAITING_PICKUP"))
        assertEquals("-", BookingDisplayStatus.UNKNOWN.label)
    }

    @Test
    fun `every pill has Indonesian copy`() {
        assertEquals("Menunggu", BookingDisplayStatus.PENDING.label)
        assertEquals("Disetujui", BookingDisplayStatus.APPROVED.label)
        assertEquals("Berlangsung", BookingDisplayStatus.ONGOING.label)
        assertEquals("Selesai", BookingDisplayStatus.COMPLETED.label)
        assertEquals("Kedaluwarsa", BookingDisplayStatus.EXPIRED.label)
        assertEquals("Ditolak", BookingDisplayStatus.REJECTED.label)
        assertEquals("Dibatalkan", BookingDisplayStatus.CANCELLED.label)
        assertEquals("-", BookingDisplayStatus.UNKNOWN.label)
    }

    @Test
    fun `no pill is ever left blank`() {
        BookingDisplayStatus.entries.forEach { status ->
            assertEquals("$status must have a label", true, status.label.isNotBlank())
        }
    }

    /** Round-trips: the enum's own name is always a key it accepts back. */
    @Test
    fun `every entry parses back from its own name`() {
        BookingDisplayStatus.entries.filter { it != BookingDisplayStatus.UNKNOWN }.forEach { status ->
            assertEquals(status, BookingDisplayStatus.fromApiKey(status.name))
        }
        // UNKNOWN is the fallback, not a wire value — but it survives the round trip anyway.
        assertEquals(BookingDisplayStatus.UNKNOWN, BookingDisplayStatus.fromApiKey("UNKNOWN"))
    }
}
