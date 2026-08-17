package com.android.feature.jadwal.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the day convention, which is the one thing in this feature that is wrong by exactly one if
 * anybody guesses.
 *
 * Core stores `dayOfWeek` JS-style: the schedule schema validates `0..6`
 * (`src/server/features/schedule/schema/index.ts`) and the calendar service matches occurrences with
 * `date.getDay() === schedule.dayOfWeek`. So **0 is Minggu and 6 is Sabtu** — not `java.time`'s
 * Senin=1..Minggu=7, which the Android side hands over whenever it starts from a `DayOfWeek`. Both
 * readings meet here and nowhere else, so if this table and the mapper ever drift apart, the
 * timetable shows the wrong day's lessons and looks perfectly fine doing it.
 */
class DayOfWeekLabelsTest {

    @Test
    fun `zero is Minggu and six is Sabtu, the whole week in between`() {
        assertEquals("Minggu", DayOfWeekLabels.label(0))
        assertEquals("Senin", DayOfWeekLabels.label(1))
        assertEquals("Selasa", DayOfWeekLabels.label(2))
        assertEquals("Rabu", DayOfWeekLabels.label(3))
        assertEquals("Kamis", DayOfWeekLabels.label(4))
        assertEquals("Jumat", DayOfWeekLabels.label(5))
        assertEquals("Sabtu", DayOfWeekLabels.label(6))
    }

    /**
     * The ISO-8601 reading is tolerated on the one value where the two conventions disagree: a
     * `java.time` Sunday arrives as 7, and both spellings have to land on the same label rather than
     * on "Hari 7".
     */
    @Test
    fun `seven is the ISO spelling of the same Minggu`() {
        assertEquals(DayOfWeekLabels.label(0), DayOfWeekLabels.label(7))
        assertEquals("Minggu", DayOfWeekLabels.label(7))
    }

    /** A value outside both conventions is still shown, never swallowed into a wrong day. */
    @Test
    fun `a day nobody recognises is labelled as itself`() {
        assertEquals("Hari 9", DayOfWeekLabels.label(9))
        assertEquals("Hari -1", DayOfWeekLabels.label(-1))
    }

    /**
     * The school week reads Senin-first. Minggu is 0 server-side, so sorting on the raw integer
     * would open the timetable on a day with no lessons — [DayOfWeekLabels.orderIndex] is what
     * moves it to the end, in both spellings.
     */
    @Test
    fun `the tab order runs Senin to Sabtu with Minggu last`() {
        val shuffled = listOf(6, 0, 3, 1, 7, 5, 2, 4)

        assertEquals(
            listOf(1, 2, 3, 4, 5, 6, 0, 7),
            shuffled.sortedBy { DayOfWeekLabels.orderIndex(it) },
        )
    }

    @Test
    fun `both spellings of Minggu sort to the same place`() {
        assertEquals(7, DayOfWeekLabels.orderIndex(0))
        assertEquals(7, DayOfWeekLabels.orderIndex(7))
    }

    @Test
    fun `a weekday sorts by its own number`() {
        (1..6).forEach { assertEquals(it, DayOfWeekLabels.orderIndex(it)) }
    }
}
