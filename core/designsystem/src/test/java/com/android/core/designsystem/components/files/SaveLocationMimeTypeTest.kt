package com.android.core.designsystem.components.files

import org.junit.Assert.assertEquals
import org.junit.Test

class SaveLocationMimeTypeTest {

    private val byExtension = mapOf(
        "pdf" to "application/pdf",
        "jpg" to "image/jpeg",
    )

    /** The picker offers the type as the file's kind, so a known extension must keep its own. */
    @Test
    fun `a known extension maps to its type whatever its case`() {
        assertEquals("application/pdf", mimeTypeForFileName("sertifikat.pdf", byExtension::get))
        assertEquals("image/jpeg", mimeTypeForFileName("FOTO.JPG", byExtension::get))
        assertEquals("application/pdf", mimeTypeForFileName("rekap.nilai.pdf", byExtension::get))
    }

    @Test
    fun `an unknown or missing extension falls back to a generic type`() {
        assertEquals("application/octet-stream", mimeTypeForFileName("lampiran.xyz", byExtension::get))
        assertEquals("application/octet-stream", mimeTypeForFileName("Lampiran", byExtension::get))
        assertEquals("application/octet-stream", mimeTypeForFileName("berkas.", byExtension::get))
    }
}
