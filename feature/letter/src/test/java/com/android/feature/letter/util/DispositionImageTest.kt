package com.android.feature.letter.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DispositionImageTest {

    @Test
    fun `the first quality that fits is the one kept`() {
        val tried = mutableListOf<Int>()
        val result = encodeUnderLimit(limit = 100, startQuality = 85, minQuality = 40, step = 10) { quality ->
            tried += quality
            ByteArray(quality * 2)
        }

        assertEquals(listOf(85, 75, 65, 55, 45), tried)
        assertEquals(45 * 2, result?.size)
    }

    @Test
    fun `an image that already fits is encoded once`() {
        var calls = 0
        val result = encodeUnderLimit(limit = 1000, startQuality = 85, minQuality = 40, step = 10) {
            calls++
            ByteArray(10)
        }

        assertEquals(1, calls)
        assertEquals(10, result?.size)
    }

    @Test
    fun `nothing fits gives null after trying the minimum quality`() {
        val tried = mutableListOf<Int>()
        val result = encodeUnderLimit(limit = 10, startQuality = 85, minQuality = 40, step = 20) { quality ->
            tried += quality
            ByteArray(1000)
        }

        assertNull(result)
        assertEquals(listOf(85, 65, 45, 40), tried)
    }

    @Test
    fun `the ceiling is 2 MiB`() {
        assertEquals(2 * 1024 * 1024, DispositionImage.MAX_BYTES)
    }
}
