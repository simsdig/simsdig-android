package com.android.feature.attendance.util

import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Every EXIF orientation, turned the way [ExifTurn] says, lands on the picture the tag describes.
 *
 * The photo is a 2 x 3 grid with no symmetry, so a wrong turn or a missing mirror cannot pass by luck.
 * The expected picture comes straight from the EXIF definition of each tag, not from [ExifTurn].
 */
class ExifTurnTest {

    private val stored = listOf(
        listOf(1, 2, 3),
        listOf(4, 5, 6)
    )

    @Test
    fun `an upright or unknown tag needs no turn`() {
        assertNull(ExifTurn.of(ExifInterface.ORIENTATION_NORMAL))
        assertNull(ExifTurn.of(ExifInterface.ORIENTATION_UNDEFINED))
        assertNull(ExifTurn.of(42))
    }

    @Test
    fun `a mirrored selfie is mirrored back`() {
        assertUpright(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, expected = stored.map { it.reversed() })
    }

    @Test
    fun `a photo upside down is turned half way`() {
        assertUpright(ExifInterface.ORIENTATION_ROTATE_180, expected = stored.reversed().map { it.reversed() })
    }

    @Test
    fun `a photo flipped top to bottom is flipped back`() {
        assertUpright(ExifInterface.ORIENTATION_FLIP_VERTICAL, expected = stored.reversed())
    }

    @Test
    fun `a photo on its side is turned a quarter either way`() {
        assertUpright(
            ExifInterface.ORIENTATION_ROTATE_90,
            expected = listOf(listOf(4, 1), listOf(5, 2), listOf(6, 3))
        )
        assertUpright(
            ExifInterface.ORIENTATION_ROTATE_270,
            expected = listOf(listOf(3, 6), listOf(2, 5), listOf(1, 4))
        )
    }

    @Test
    fun `a mirrored selfie on its side, what CameraX writes for the front camera, is stood upright`() {
        // TRANSPOSE mirrors across the top-left to bottom-right diagonal.
        assertUpright(
            ExifInterface.ORIENTATION_TRANSPOSE,
            expected = listOf(listOf(1, 4), listOf(2, 5), listOf(3, 6))
        )
        // TRANSVERSE mirrors across the other diagonal.
        assertUpright(
            ExifInterface.ORIENTATION_TRANSVERSE,
            expected = listOf(listOf(6, 3), listOf(5, 2), listOf(4, 1))
        )
    }

    private fun assertUpright(orientation: Int, expected: List<List<Int>>) {
        val turn = requireNotNull(ExifTurn.of(orientation)) { "no turn for orientation $orientation" }
        var picture = stored
        repeat(turn.degrees / 90) { picture = picture.turnedClockwise() }
        if (turn.mirrored) picture = picture.map { it.reversed() }
        assertEquals("orientation $orientation", expected, picture)
    }

    private fun List<List<Int>>.turnedClockwise(): List<List<Int>> =
        first().indices.map { column -> indices.reversed().map { row -> this[row][column] } }
}
