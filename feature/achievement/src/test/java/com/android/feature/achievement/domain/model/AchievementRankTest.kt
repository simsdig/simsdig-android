package com.android.feature.achievement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `rank` is the one field on this form where the empty-looking value is a real one: the server takes
 * an integer 0..99 and reads 0 as "this award carries no placement". Two naive readings break it —
 * a form that treats "0" as an unfilled field, and a card that renders it as "Juara 0" — so both
 * directions are pinned here (AND-100).
 */
class AchievementRankTest {

    @Test
    fun `zero is a value, not a blank`() {
        assertEquals(0, AchievementRank.parse("0"))
        assertEquals(AchievementRank.NONE, AchievementRank.parse("0"))
    }

    @Test
    fun `an empty field is the only thing that counts as missing`() {
        assertNull(AchievementRank.parse(""))
        assertNull(AchievementRank.parse("   "))
    }

    @Test
    fun `the accepted range is the server's 0 to 99`() {
        assertEquals(1, AchievementRank.parse("1"))
        assertEquals(99, AchievementRank.parse("99"))
        assertNull(AchievementRank.parse("100"))
        assertNull(AchievementRank.parse("-1"))
    }

    @Test
    fun `anything that is not a whole number is rejected`() {
        assertNull(AchievementRank.parse("1.5"))
        assertNull(AchievementRank.parse("1,5"))
        assertNull(AchievementRank.parse("satu"))
        assertNull(AchievementRank.parse("1e2"))
    }

    @Test
    fun `zero is labelled in words instead of Juara 0`() {
        assertEquals("Tanpa peringkat", AchievementRank.label(0))
    }

    @Test
    fun `an actual placement keeps its number`() {
        assertEquals("Juara 1", AchievementRank.label(1))
        assertEquals("Juara 99", AchievementRank.label(99))
    }

    @Test
    fun `nothing is rendered for a rank the server should never send`() {
        assertNull(AchievementRank.label(null))
        assertNull(AchievementRank.label(-1))
    }
}
