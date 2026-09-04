package com.android.core.designsystem.adaptive

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The three buckets are the whole contract every feature module builds on (SG-32): 600dp and
 * 840dp are Material 3's thresholds, taken from the library rather than restated, and this pins
 * both edges of each so nobody can move one by accident.
 */
class WindowWidthTest {

    @Test
    fun `every phone width is compact`() {
        assertEquals(WindowWidth.COMPACT, WindowWidth.fromWidth(0.dp))
        assertEquals(WindowWidth.COMPACT, WindowWidth.fromWidth(360.dp))
        assertEquals(WindowWidth.COMPACT, WindowWidth.fromWidth(412.dp))
        assertEquals(WindowWidth.COMPACT, WindowWidth.fromWidth(599.dp))
    }

    @Test
    fun `600dp is the first medium width and 839dp the last`() {
        assertEquals(WindowWidth.MEDIUM, WindowWidth.fromWidth(600.dp))
        assertEquals(WindowWidth.MEDIUM, WindowWidth.fromWidth(800.dp))
        assertEquals(WindowWidth.MEDIUM, WindowWidth.fromWidth(839.dp))
    }

    @Test
    fun `840dp and anything wider is expanded`() {
        assertEquals(WindowWidth.EXPANDED, WindowWidth.fromWidth(840.dp))
        assertEquals(WindowWidth.EXPANDED, WindowWidth.fromWidth(1280.dp))
        assertEquals(WindowWidth.EXPANDED, WindowWidth.fromWidth(1920.dp))
    }

    @Test
    fun `a fraction below a threshold stays in the lower bucket`() {
        assertEquals(WindowWidth.COMPACT, WindowWidth.fromWidth(599.9f.dp))
        assertEquals(WindowWidth.MEDIUM, WindowWidth.fromWidth(839.9f.dp))
    }

    @Test
    fun `columns default to double and triple the phone count`() {
        assertEquals(2, WindowWidth.COMPACT.columns(compact = 2))
        assertEquals(4, WindowWidth.MEDIUM.columns(compact = 2))
        assertEquals(6, WindowWidth.EXPANDED.columns(compact = 2))
    }

    @Test
    fun `explicit medium and expanded counts win over the defaults`() {
        assertEquals(4, WindowWidth.COMPACT.columns(compact = 4, medium = 6, expanded = 8))
        assertEquals(6, WindowWidth.MEDIUM.columns(compact = 4, medium = 6, expanded = 8))
        assertEquals(8, WindowWidth.EXPANDED.columns(compact = 4, medium = 6, expanded = 8))
    }

    @Test
    fun `a single column on a phone still widens on a tablet`() {
        assertEquals(1, WindowWidth.COMPACT.columns(compact = 1))
        assertEquals(2, WindowWidth.MEDIUM.columns(compact = 1))
        assertEquals(3, WindowWidth.EXPANDED.columns(compact = 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a grid cannot have zero columns in any bucket`() {
        WindowWidth.EXPANDED.columns(compact = 2, medium = 4, expanded = 0)
    }
}
