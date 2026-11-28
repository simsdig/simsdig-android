package com.android.feature.cbt.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * Every date and duration string the CBT screens render.
 *
 * The formatters are pinned to `Locale("id", "ID")` inside the object itself, so nothing here
 * depends on the machine's default locale. What the exact short day/month names are does depend on
 * the JDK's CLDR data, so the assertions that would be brittle about that compose against
 * [ExamDateUtils.monthName] rather than restating it — the shape of the line is what this module
 * decides, the abbreviation is not.
 */
class ExamDateUtilsTest {

    /** U+2013, spelled out so the assertion cannot drift on a file-encoding change. */
    private val enDash = "–"

    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 7, day, hour, minute)

    @Test
    fun `a proof time is a zero-padded day, the full Indonesian month and a 24-hour clock`() {
        assertEquals("05 Juli 2026, 08:05", ExamDateUtils.proofDateTime(at(5, 8, 5)))
        assertEquals("21 Juli 2026, 17:30", ExamDateUtils.proofDateTime(at(21, 17, 30)))
    }

    // ---- the window line -------------------------------------------------------------------------

    @Test
    fun `a window that opens and closes the same day is two clock times`() {
        assertEquals("08:00 $enDash 10:00", ExamDateUtils.window(at(21, 8), at(21, 10)))
    }

    @Test
    fun `a window that spans days names the closing date as well`() {
        val due = at(22, 10)

        assertEquals(
            "08:00 $enDash 22 ${ExamDateUtils.monthName(due)}, 10:00",
            ExamDateUtils.window(at(21, 8), due),
        )
    }

    @Test
    fun `a window with only a closing time says until when`() {
        val due = at(21, 10)

        assertEquals("Sampai ${ExamDateUtils.windowDateTime(due)}", ExamDateUtils.window(null, due))
    }

    @Test
    fun `a window with only an opening time says from when`() {
        assertEquals("Mulai 08:00", ExamDateUtils.window(at(21, 8), null))
    }

    @Test
    fun `an exam with no window at all has no line`() {
        assertNull(ExamDateUtils.window(null, null))
    }

    @Test
    fun `a same-day window is decided by the date, not by how few hours apart it is`() {
        // 23:00 to 01:00 is two hours but two days, so it takes the long form.
        val due = at(22, 1)

        assertEquals(
            "23:00 $enDash 22 ${ExamDateUtils.monthName(due)}, 01:00",
            ExamDateUtils.window(at(21, 23), due),
        )
    }

    // ---- the countdown-to-opening line -----------------------------------------------------------

    @Test
    fun `a target under an hour is counted in minutes`() {
        assertEquals("45 menit", ExamDateUtils.timeUntil(at(21, 8), at(21, 8, 45)))
        assertEquals("1 menit", ExamDateUtils.timeUntil(at(21, 8), at(21, 8, 1)))
    }

    @Test
    fun `a whole number of hours drops the minutes`() {
        assertEquals("3 jam", ExamDateUtils.timeUntil(at(21, 8), at(21, 11)))
    }

    @Test
    fun `hours and minutes are both named when both are there`() {
        assertEquals("2 jam 10 menit", ExamDateUtils.timeUntil(at(21, 8), at(21, 10, 10)))
    }

    @Test
    fun `under a minute is said in words rather than as zero`() {
        assertEquals(
            "kurang dari semenit",
            ExamDateUtils.timeUntil(at(21, 8), at(21, 8).plusSeconds(30)),
        )
        assertEquals("kurang dari semenit", ExamDateUtils.timeUntil(at(21, 8), at(21, 8)))
    }

    /** Past that the date itself is the useful answer, and a "2 hari lagi" line on every card is
     *  noise the student has to read past. */
    @Test
    fun `a day out or more has no countdown at all`() {
        assertNull(ExamDateUtils.timeUntil(at(21, 8), at(22, 8)))
        assertNull(ExamDateUtils.timeUntil(at(21, 8), at(25, 8)))
    }

    @Test
    fun `just under a day still counts`() {
        assertEquals("23 jam 59 menit", ExamDateUtils.timeUntil(at(21, 8), at(22, 7, 59)))
    }

    @Test
    fun `a target already behind has no countdown`() {
        assertNull(ExamDateUtils.timeUntil(at(21, 8), at(21, 7)))
        assertNull(ExamDateUtils.timeUntil(at(21, 8), at(20, 8)))
    }

    // ---- the running clock ------------------------------------------------------------------------

    @Test
    fun `under an hour the clock is minutes and seconds`() {
        assertEquals("05:09", ExamDateUtils.remainingTime(309))
        assertEquals("00:00", ExamDateUtils.remainingTime(0))
        assertEquals("59:59", ExamDateUtils.remainingTime(3599))
    }

    @Test
    fun `at exactly one hour the clock grows an hours column`() {
        assertEquals("1:00:00", ExamDateUtils.remainingTime(3600))
        assertEquals("1:05:09", ExamDateUtils.remainingTime(3909))
        assertEquals("10:00:00", ExamDateUtils.remainingTime(36_000))
    }

    @Test
    fun `a negative remainder is clamped rather than rendered as a negative clock`() {
        assertEquals("00:00", ExamDateUtils.remainingTime(-1))
        assertEquals("00:00", ExamDateUtils.remainingTime(-3600))
    }

    // ---- the short names -------------------------------------------------------------------------

    /** Some ICU versions append a period to the short day/month; the list's date column stacks
     *  these under a numeral, where a stray dot just reads as dirt. */
    @Test
    fun `no short day or month name carries a trailing period`() {
        (1..12).forEach { month ->
            val date = LocalDateTime.of(2026, month, 1, 8, 0)
            assertFalse(ExamDateUtils.monthName(date), ExamDateUtils.monthName(date).endsWith("."))
            assertTrue(ExamDateUtils.monthName(date).isNotBlank())
        }
        (1..7).forEach { day ->
            val date = LocalDateTime.of(2026, 7, 19 + day, 8, 0)
            assertFalse(ExamDateUtils.dayName(date), ExamDateUtils.dayName(date).endsWith("."))
            assertTrue(ExamDateUtils.dayName(date).isNotBlank())
        }
    }

    @Test
    fun `the clock is zero-padded to two digits on both sides`() {
        assertEquals("08:05", ExamDateUtils.clock(at(21, 8, 5)))
        assertEquals("00:00", ExamDateUtils.clock(at(21, 0, 0)))
        assertEquals("23:59", ExamDateUtils.clock(at(21, 23, 59)))
    }

    @Test
    fun `the long form carries the day, the month, the year and the time`() {
        val formatted = ExamDateUtils.windowDateTime(at(21, 8))

        assertTrue(formatted, formatted.startsWith("21 "))
        assertTrue(formatted, formatted.contains("2026"))
        assertTrue(formatted, formatted.endsWith("08:00"))
    }
}
