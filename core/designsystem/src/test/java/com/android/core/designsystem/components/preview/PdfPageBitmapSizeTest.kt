package com.android.core.designsystem.components.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bitmap a PDF page renders into: ordinary pages as sharp as before, oversized ones capped. */
class PdfPageBitmapSizeTest {

    private fun PdfPageBitmapSize.pixels() = width.toLong() * height

    private fun assertWithinCap(size: PdfPageBitmapSize) {
        assertTrue("$size exceeds the pixel cap", size.pixels() <= PDF_PAGE_MAX_PIXELS)
        assertTrue("$size exceeds the side cap", size.width <= PDF_PAGE_MAX_SIDE)
        assertTrue("$size exceeds the side cap", size.height <= PDF_PAGE_MAX_SIDE)
    }

    @Test
    fun `an A4 page renders at two pixels per point`() {
        assertEquals(PdfPageBitmapSize(1190, 1684), pdfPageBitmapSize(595, 842))
    }

    @Test
    fun `a Letter page renders at two pixels per point`() {
        assertEquals(PdfPageBitmapSize(1224, 1584), pdfPageBitmapSize(612, 792))
    }

    @Test
    fun `a landscape A4 page renders at two pixels per point`() {
        assertEquals(PdfPageBitmapSize(1684, 1190), pdfPageBitmapSize(842, 595))
    }

    @Test
    fun `an A3 page still renders at two pixels per point`() {
        assertEquals(PdfPageBitmapSize(1684, 2382), pdfPageBitmapSize(842, 1191))
    }

    @Test
    fun `an A0 poster is shrunk to the pixel cap with its aspect ratio kept`() {
        val size = pdfPageBitmapSize(2384, 3370)

        assertWithinCap(size)
        assertTrue("$size wastes the budget", size.pixels() > PDF_PAGE_MAX_PIXELS * 99 / 100)
        assertEquals(2384.0 / 3370.0, size.width.toDouble() / size.height, 0.001)
    }

    @Test
    fun `a 300 dpi scan saved at its pixel size stays far below the 128 MB that crashed`() {
        val size = pdfPageBitmapSize(2480, 3508)

        assertWithinCap(size)
        assertTrue(size.pixels() * 4 <= 16L * 1024 * 1024)
    }

    @Test
    fun `a long narrow page is held to the side cap`() {
        val size = pdfPageBitmapSize(200, 14_400)

        assertWithinCap(size)
        assertEquals(PDF_PAGE_MAX_SIDE, size.height)
    }

    @Test
    fun `the largest page a PDF can declare fits the caps`() {
        assertWithinCap(pdfPageBitmapSize(14_400, 14_400))
    }

    @Test
    fun `a page with a zero or negative side still gets a drawable bitmap`() {
        assertEquals(PdfPageBitmapSize(2, 2), pdfPageBitmapSize(0, -5))
        val sliver = pdfPageBitmapSize(1, 14_400)
        assertTrue(sliver.width >= 1)
        assertWithinCap(sliver)
    }
}
