package com.android.core.designsystem.adaptive

import androidx.compose.ui.unit.Constraints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `contentWidth()` promises two things: below the cap it changes nothing at all, and above it the
 * content is capped and centred. The first is the hard constraint of the whole tablet pass (phone
 * rendering must not change), so it is pinned here in pixels rather than argued about.
 */
class ContentWidthLayoutTest {

    private val cap = 640

    @Test
    fun `a parent narrower than the cap passes its constraints through untouched`() {
        val phone = Constraints(minWidth = 0, maxWidth = 372, minHeight = 0, maxHeight = 915)

        assertFalse(ContentWidthLayout.applies(phone, cap))
        assertEquals(phone, ContentWidthLayout.childConstraints(phone, cap))
        assertEquals(372, ContentWidthLayout.width(phone, cap, childWidth = 372))
        assertEquals(0, ContentWidthLayout.offsetX(width = 372, childWidth = 372))
    }

    @Test
    fun `a parent exactly the cap wide is still a no-op`() {
        val edge = Constraints(minWidth = 0, maxWidth = 640, minHeight = 0, maxHeight = 800)

        assertFalse(ContentWidthLayout.applies(edge, cap))
        assertEquals(edge, ContentWidthLayout.childConstraints(edge, cap))
        assertEquals(640, ContentWidthLayout.width(edge, cap, childWidth = 640))
    }

    @Test
    fun `an exact phone width from the parent is passed through as it is`() {
        val exact = Constraints.fixed(width = 412, height = 48)

        assertEquals(exact, ContentWidthLayout.childConstraints(exact, cap))
        assertEquals(412, ContentWidthLayout.width(exact, cap, childWidth = 412))
    }

    @Test
    fun `an unbounded width is left alone because there is nothing to centre in`() {
        val scroller = Constraints(minWidth = 0, maxWidth = Constraints.Infinity, minHeight = 0, maxHeight = 48)

        assertFalse(ContentWidthLayout.applies(scroller, cap))
        assertEquals(scroller, ContentWidthLayout.childConstraints(scroller, cap))
        assertEquals(280, ContentWidthLayout.width(scroller, cap, childWidth = 280))
    }

    @Test
    fun `a wider parent caps the content and keeps the full width for itself`() {
        val tablet = Constraints(minWidth = 0, maxWidth = 1280, minHeight = 0, maxHeight = 800)

        assertTrue(ContentWidthLayout.applies(tablet, cap))
        val child = ContentWidthLayout.childConstraints(tablet, cap)
        assertEquals(0, child.minWidth)
        assertEquals(640, child.maxWidth)
        assertEquals(0, child.minHeight)
        assertEquals(800, child.maxHeight)
        assertEquals(1280, ContentWidthLayout.width(tablet, cap, childWidth = 640))
        assertEquals(320, ContentWidthLayout.offsetX(width = 1280, childWidth = 640))
    }

    @Test
    fun `an exact width wider than the cap is honoured while the content is still capped`() {
        val filled = Constraints.fixed(width = 1280, height = 56)

        val child = ContentWidthLayout.childConstraints(filled, cap)
        assertEquals(640, child.minWidth)
        assertEquals(640, child.maxWidth)
        assertEquals(56, child.minHeight)
        assertEquals(56, child.maxHeight)
        assertEquals(1280, ContentWidthLayout.width(filled, cap, childWidth = 640))
    }

    @Test
    fun `content narrower than the cap is centred too`() {
        val tablet = Constraints(minWidth = 0, maxWidth = 800, minHeight = 0, maxHeight = 1280)

        assertEquals(800, ContentWidthLayout.width(tablet, cap, childWidth = 300))
        assertEquals(250, ContentWidthLayout.offsetX(width = 800, childWidth = 300))
    }

    @Test
    fun `one pixel over the cap is enough to engage it`() {
        val justOver = Constraints(minWidth = 0, maxWidth = 641, minHeight = 0, maxHeight = 100)

        assertTrue(ContentWidthLayout.applies(justOver, cap))
        assertEquals(640, ContentWidthLayout.childConstraints(justOver, cap).maxWidth)
        assertEquals(641, ContentWidthLayout.width(justOver, cap, childWidth = 640))
        assertEquals(0, ContentWidthLayout.offsetX(width = 641, childWidth = 640))
    }
}
