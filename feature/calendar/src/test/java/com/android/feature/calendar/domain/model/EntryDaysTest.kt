package com.android.feature.calendar.domain.model

import com.android.feature.calendar.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * The server answers every entry overlapping the asked month, so a range is stored once and drawn on
 * each of its dates by these two functions. A slip here does not fail loudly: the dots simply stop
 * at the month boundary, or the list under the grid forgets a holiday that started last month.
 */
class EntryDaysTest {

    private val december = YearMonth.of(2026, 12)

    @Test
    fun `a range marks every date it covers inside the month`() {
        val classMeeting = entry(kind = EntryKind.EVENT, start = LocalDate.of(2026, 12, 14), end = LocalDate.of(2026, 12, 17))

        val kinds = kindsByDate(listOf(classMeeting), december)

        assertEquals((14..17).map { LocalDate.of(2026, 12, it) }.toSet(), kinds.keys)
        assertTrue(kinds.values.all { it == setOf(EntryKind.EVENT) })
    }

    @Test
    fun `a range crossing into the next month is cut at the month's last day`() {
        val semesterBreak = entry(start = LocalDate.of(2026, 12, 21), end = LocalDate.of(2027, 1, 2))

        val kinds = kindsByDate(listOf(semesterBreak), december)

        assertEquals(11, kinds.size)
        assertEquals(LocalDate.of(2026, 12, 31), kinds.keys.max())
    }

    @Test
    fun `a range that started last month marks the new month from its first day`() {
        val semesterBreak = entry(start = LocalDate.of(2026, 12, 21), end = LocalDate.of(2027, 1, 2))

        val kinds = kindsByDate(listOf(semesterBreak), YearMonth.of(2027, 1))

        assertEquals(setOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 2)), kinds.keys)
    }

    @Test
    fun `a date with a Libur and a Kegiatan carries both kinds, and two Libur still one`() {
        val christmas = entry(id = "a", start = LocalDate.of(2026, 12, 25))
        val semesterBreak = entry(id = "b", start = LocalDate.of(2026, 12, 21), end = LocalDate.of(2027, 1, 2))
        val party = entry(id = "c", kind = EntryKind.EVENT, start = LocalDate.of(2026, 12, 25))

        val kinds = kindsByDate(listOf(christmas, semesterBreak, party), december)

        assertEquals(setOf(EntryKind.HOLIDAY, EntryKind.EVENT), kinds.getValue(LocalDate.of(2026, 12, 25)))
        assertEquals(setOf(EntryKind.HOLIDAY), kinds.getValue(LocalDate.of(2026, 12, 24)))
    }

    @Test
    fun `the list of a date keeps the server's order and holds every entry covering it`() {
        val semesterBreak = entry(id = "break", start = LocalDate.of(2026, 12, 21), end = LocalDate.of(2027, 1, 2))
        val christmas = entry(id = "christmas", start = LocalDate.of(2026, 12, 25))
        val earlier = entry(id = "earlier", start = LocalDate.of(2026, 12, 10))

        val onChristmas = entriesOn(listOf(semesterBreak, christmas, earlier), LocalDate.of(2026, 12, 25))

        assertEquals(listOf("break", "christmas"), onChristmas.map { it.id })
    }

    @Test
    fun `both ends of a range are inside it`() {
        val range = entry(start = LocalDate.of(2026, 12, 14), end = LocalDate.of(2026, 12, 17))

        assertTrue(range.covers(LocalDate.of(2026, 12, 14)))
        assertTrue(range.covers(LocalDate.of(2026, 12, 17)))
        assertFalse(range.covers(LocalDate.of(2026, 12, 13)))
        assertFalse(range.covers(LocalDate.of(2026, 12, 18)))
    }
}
