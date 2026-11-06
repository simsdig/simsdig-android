package com.android.core.common.files

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

class PickedFileTest {

    private fun read(
        bytes: ByteArray = ByteArray(10),
        declaredSize: Long? = bytes.size.toLong(),
        maxBytes: Long = 10,
        open: () -> InputStream? = { ByteArrayInputStream(bytes) },
    ) = readPickedFile("tugas.pdf", "application/pdf", declaredSize, maxBytes, open)

    @Test
    fun `a file within the limit is read whole with what the provider reported`() {
        val bytes = ByteArray(10) { it.toByte() }

        val picked = read(bytes = bytes) as PickedFile.Read

        assertArrayEquals(bytes, picked.bytes)
        assertEquals("tugas.pdf", picked.name)
        assertEquals("application/pdf", picked.mimeType)
    }

    @Test
    fun `a file whose declared size is over the limit is refused without being opened`() {
        var opened = false

        val picked = read(declaredSize = 11, open = { opened = true; ByteArrayInputStream(ByteArray(11)) })

        assertTrue(picked is PickedFile.TooLarge)
        assertFalse(opened)
    }

    @Test
    fun `a file with no declared size is refused once the bytes pass the limit`() {
        val picked = read(bytes = ByteArray(64 * 1024), declaredSize = null, maxBytes = 20_000)

        assertTrue(picked is PickedFile.TooLarge)
    }

    @Test
    fun `a file whose provider understated its size is still refused`() {
        val picked = read(bytes = ByteArray(11), declaredSize = 5)

        assertTrue(picked is PickedFile.TooLarge)
    }

    @Test
    fun `a file the provider cannot open is unreadable`() {
        val picked = read(open = { throw FileNotFoundException("not on device") })

        assertTrue(picked is PickedFile.Unreadable)
        assertEquals("tugas.pdf", picked.name)
    }

    @Test
    fun `a file whose permission was revoked is unreadable`() {
        val picked = read(open = { throw SecurityException("revoked") })

        assertTrue(picked is PickedFile.Unreadable)
    }

    @Test
    fun `a stream that breaks halfway is unreadable`() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("network lost")
        }

        val picked = read(open = { broken })

        assertTrue(picked is PickedFile.Unreadable)
    }

    @Test
    fun `a provider that opens no stream is unreadable`() {
        val picked = read(open = { null })

        assertTrue(picked is PickedFile.Unreadable)
    }
}
