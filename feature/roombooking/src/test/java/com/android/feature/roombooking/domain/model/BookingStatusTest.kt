package com.android.feature.roombooking.domain.model

import com.android.feature.roombooking.booking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * The underlying booking state — the value the status chips filter on, and the only thing
 * `canCancel` looks at.
 *
 * `canCancel` is deliberately narrow (a booker may cancel their own request while it is still
 * pending) and deliberately blind to the clock: a PENDING booking whose window closed last week
 * still offers "Batalkan", and the refusal only arrives from the server as a 400.
 */
class BookingStatusTest {

    @Test
    fun `the four states the server sends are recognised`() {
        assertEquals(BookingStatus.PENDING, BookingStatus.fromApiKey("PENDING"))
        assertEquals(BookingStatus.APPROVED, BookingStatus.fromApiKey("APPROVED"))
        assertEquals(BookingStatus.REJECTED, BookingStatus.fromApiKey("REJECTED"))
        assertEquals(BookingStatus.CANCELLED, BookingStatus.fromApiKey("CANCELLED"))
    }

    @Test
    fun `case and padding do not change the state`() {
        assertEquals(BookingStatus.PENDING, BookingStatus.fromApiKey("pending"))
        assertEquals(BookingStatus.APPROVED, BookingStatus.fromApiKey("  Approved "))
        assertEquals(BookingStatus.CANCELLED, BookingStatus.fromApiKey("\ncancelled\t"))
    }

    @Test
    fun `anything else is UNKNOWN rather than a crash`() {
        assertEquals(BookingStatus.UNKNOWN, BookingStatus.fromApiKey(null))
        assertEquals(BookingStatus.UNKNOWN, BookingStatus.fromApiKey(""))
        assertEquals(BookingStatus.UNKNOWN, BookingStatus.fromApiKey("   "))
        assertEquals(BookingStatus.UNKNOWN, BookingStatus.fromApiKey("AWAITING_REVIEW"))
        // The American spelling is a different string, and the server does not send it.
        assertEquals(BookingStatus.UNKNOWN, BookingStatus.fromApiKey("CANCELED"))
    }

    @Test
    fun `every entry parses back from its own name`() {
        BookingStatus.entries.forEach { status ->
            assertEquals(status, BookingStatus.fromApiKey(status.name))
        }
    }

    // ---------- canCancel ----------

    @Test
    fun `only a pending booking can be cancelled`() {
        assertTrue(booking(status = BookingStatus.PENDING).canCancel)
        assertFalse(booking(status = BookingStatus.APPROVED).canCancel)
        assertFalse(booking(status = BookingStatus.REJECTED).canCancel)
        assertFalse(booking(status = BookingStatus.CANCELLED).canCancel)
        assertFalse(booking(status = BookingStatus.UNKNOWN).canCancel)
    }

    /**
     * The clock plays no part. A request left unreviewed until after its own window closed still
     * shows "Batalkan", and the reader only learns otherwise when the server answers 400 with
     * "Peminjaman ini tidak bisa dibatalkan".
     */
    @Test
    fun `a pending booking whose window has already passed still offers Batalkan`() {
        val stale = booking(
            status = BookingStatus.PENDING,
            displayStatus = BookingDisplayStatus.EXPIRED,
            startAt = LocalDateTime.of(2020, 1, 1, 8, 0),
            endAt = LocalDateTime.of(2020, 1, 1, 10, 0),
        )

        assertTrue(stale.canCancel)
    }

    /** And the richer display status never overrules it in the other direction either. */
    @Test
    fun `an approved booking still showing as ongoing cannot be cancelled`() {
        val ongoing = booking(status = BookingStatus.APPROVED, displayStatus = BookingDisplayStatus.ONGOING)

        assertFalse(ongoing.canCancel)
    }
}
