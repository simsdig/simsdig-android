package com.android.coreapp.ui.screen.home.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Beranda header: greeting copy, avatar initials and how far it has collapsed. */
class HomeHeaderTest {

    @Test
    fun `the greeting is in sentence case, by the hour`() {
        assertEquals("Selamat pagi", greetings(7))
        assertEquals("Selamat siang", greetings(13))
        assertEquals("Selamat malam", greetings(20))
    }

    @Test
    fun `the avatar shows up to two initials`() {
        assertEquals("DA", initialsOf("Developer Account"))
        assertEquals("SA", initialsOf("  siti  aminah rahma "))
        assertEquals("B", initialsOf("Budi"))
        assertEquals("?", initialsOf(""))
    }

    @Test
    fun `the header collapses over the first 52dp of scroll`() {
        val range = 52f
        assertEquals(0f, headerCollapseFraction(0, range), 0f)
        assertEquals(0.5f, headerCollapseFraction(26, range), 0f)
        assertEquals(1f, headerCollapseFraction(52, range), 0f)
        assertEquals(1f, headerCollapseFraction(400, range), 0f)
        assertEquals(1f, headerCollapseFraction(10, 0f), 0f)
    }
}
