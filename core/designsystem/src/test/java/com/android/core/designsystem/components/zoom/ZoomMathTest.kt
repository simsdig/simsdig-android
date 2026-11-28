package com.android.core.designsystem.components.zoom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomMathTest {

    private val screen = Size(1000f, 2000f)
    private val wide = Size(1000f, 500f)

    @Test
    fun `scale is clamped between the minimum and maximum`() {
        assertEquals(1f, clampScale(0.4f, 1f, 5f), 0f)
        assertEquals(5f, clampScale(9f, 1f, 5f), 0f)
        assertEquals(3f, clampScale(3f, 1f, 5f), 0f)
    }

    @Test
    fun `a pinch past the maximum stops at the maximum`() {
        val result = zoomAbout(ZoomTransform(4f, Offset.Zero), Offset(500f, 1000f), Offset.Zero, 3f, 1f, 5f, screen, wide)
        assertEquals(5f, result.scale, 0f)
    }

    @Test
    fun `double tap toggles between the minimum and the double tap scale and resets the offset`() {
        val zoomedIn = doubleTap(ZoomTransform(1f, Offset.Zero), Offset(500f, 1000f), 1f, 2.5f, screen, screen)
        assertEquals(2.5f, zoomedIn.scale, 0f)

        val back = doubleTap(ZoomTransform(zoomedIn.scale, Offset(40f, 40f)), Offset(10f, 10f), 1f, 2.5f, screen, screen)
        assertEquals(1f, back.scale, 0f)
        assertEquals(0f, back.offset.x, 0f)
        assertEquals(0f, back.offset.y, 0f)
    }

    @Test
    fun `double tap zooms towards the tapped point`() {
        val result = doubleTap(ZoomTransform(1f, Offset.Zero), Offset(0f, 1000f), 1f, 2f, screen, screen)
        assertEquals(500f, result.offset.x, 0f)
        assertEquals(0f, result.offset.y, 0f)
    }

    @Test
    fun `offset is zero at the minimum scale`() {
        val result = clampOffset(Offset(80f, 80f), 1f, screen, screen)
        assertEquals(0f, result.x, 0f)
        assertEquals(0f, result.y, 0f)
    }

    @Test
    fun `a wide image stays centred on Y until it is taller than the screen`() {
        // 500 * 3 = 1500 < 2000, so no vertical travel; 500 * 5 = 2500 > 2000, so 250 each way.
        assertEquals(0f, clampOffset(Offset(0f, 300f), 3f, screen, wide).y, 0f)
        assertEquals(250f, clampOffset(Offset(0f, 900f), 5f, screen, wide).y, 0f)
    }

    @Test
    fun `horizontal travel is limited to half of what the image overflows the screen`() {
        assertEquals(1000f, clampOffset(Offset(5000f, 0f), 3f, screen, wide).x, 0f)
        assertEquals(-1000f, clampOffset(Offset(-5000f, 0f), 3f, screen, wide).x, 0f)
    }

    @Test
    fun `zooming keeps the point under the fingers fixed`() {
        val centroid = Offset(700f, 1200f)
        val result = zoomAbout(ZoomTransform(1f, Offset.Zero), centroid, Offset.Zero, 2f, 1f, 5f, screen, screen)
        val centre = Offset(500f, 1000f)
        // A point at the centroid maps to centre + (point - centre) * scale + offset.
        val drawn = centre + (centroid - centre) * result.scale + result.offset
        assertEquals(centroid.x, drawn.x, 0.001f)
        assertEquals(centroid.y, drawn.y, 0.001f)
    }

    @Test
    fun `a wide image fits to the width and a tall one to the height`() {
        val flat = fitted(screen, Size(2000f, 1000f))
        assertEquals(1000f, flat.width, 0f)
        assertEquals(500f, flat.height, 0f)
        val upright = fitted(screen, Size(250f, 1000f))
        assertEquals(500f, upright.width, 0f)
        assertEquals(2000f, upright.height, 0f)
    }

    @Test
    fun `an unknown intrinsic size fits to the whole container`() {
        val result = fitted(screen, Size.Zero)
        assertEquals(screen.width, result.width, 0f)
        assertEquals(screen.height, result.height, 0f)
    }
}
