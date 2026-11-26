package com.android.feature.announcement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** The server sends only a type and a URL, so the name shown and saved comes from the URL. */
class PostAttachmentTest {

    private fun nameOf(url: String) = PostAttachment(type = "DOCUMENT", url = url).fileName

    @Test
    fun `the name is the last path segment, without the query`() {
        assertEquals(
            "jadwal.pdf",
            nameOf("https://cdn01-sgp.janjianaja.net/core/posts/a1/jadwal.pdf?X-Amz-Signature=abc"),
        )
    }

    @Test
    fun `an encoded name is decoded, and a plus stays a plus`() {
        assertEquals("Jadwal UAS C++.pdf", nameOf("https://cdn01-sgp.janjianaja.net/core/posts/a1/Jadwal%20UAS%20C++.pdf"))
    }

    @Test
    fun `a separator decoded from the address cannot name a folder in Downloads`() {
        assertEquals("rapor_kelas_X.pdf", nameOf("https://cdn01-sgp.janjianaja.net/core/posts/a1/rapor%2Fkelas%5CX.pdf"))
    }

    @Test
    fun `a name that does not decode is shown as sent`() {
        assertEquals("nilai%ZZ.xlsx", nameOf("https://cdn01-sgp.janjianaja.net/core/posts/a1/nilai%ZZ.xlsx"))
    }

    @Test
    fun `an address without a name falls back to Lampiran`() {
        assertEquals("Lampiran", nameOf(""))
        assertEquals("Lampiran", nameOf("https://cdn01-sgp.janjianaja.net/"))
    }
}
