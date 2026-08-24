package com.android.feature.achievement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The three-year window CR-727 narrowed the old 70-year one down to. Every case pins "today" rather
 * than reading the clock, so the boundary days are actually asserted instead of drifting each run.
 */
class AchievementDateWindowTest {

    private val today = LocalDate.of(2026, 8, 21)

    @Test
    fun `matches the server's window length`() {
        assertEquals(3L, AchievementDateWindow.YEARS_BACK)
        assertEquals(LocalDate.of(2023, 8, 21), AchievementDateWindow.earliest(today))
    }

    @Test
    fun `today itself is inside the window`() {
        assertTrue(AchievementDateWindow.contains(today, today))
    }

    @Test
    fun `the earliest day is inside the window, the day before it is not`() {
        assertTrue(AchievementDateWindow.contains(LocalDate.of(2023, 8, 21), today))
        assertFalse(AchievementDateWindow.contains(LocalDate.of(2023, 8, 20), today))
    }

    @Test
    fun `tomorrow is out - an achievement has already happened`() {
        assertFalse(AchievementDateWindow.contains(LocalDate.of(2026, 8, 22), today))
    }

    @Test
    fun `a date from the old 70-year window is now refused`() {
        assertFalse(AchievementDateWindow.contains(LocalDate.of(2019, 5, 1), today))
    }

    @Test
    fun `parse reads the form's format and rejects anything else`() {
        assertEquals(LocalDate.of(2025, 1, 9), AchievementDateWindow.parse("2025-01-09"))
        assertNull(AchievementDateWindow.parse(null))
        assertNull(AchievementDateWindow.parse("   "))
        assertNull(AchievementDateWindow.parse("09/01/2025"))
        assertNull(AchievementDateWindow.parse("2025-13-01"))
    }

    @Test
    fun `the picker's bounds are UTC midnight of the same two days`() {
        val range = AchievementDateWindow.utcMillisRange(today)

        // 2023-08-21T00:00:00Z and 2026-08-21T00:00:00Z
        assertEquals(1_692_576_000_000L, range.first)
        assertEquals(1_787_270_400_000L, range.last)
    }

    @Test
    fun `the year grid spans exactly the window's years`() {
        assertEquals(2023..2026, AchievementDateWindow.yearRange(today))
    }

    @Test
    fun `a date on the far side of a leap day still lands three years back`() {
        val leapDay = LocalDate.of(2028, 2, 29)
        assertEquals(LocalDate.of(2025, 2, 28), AchievementDateWindow.earliest(leapDay))
    }
}
