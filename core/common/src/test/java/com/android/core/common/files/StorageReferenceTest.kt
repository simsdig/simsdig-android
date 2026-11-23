package com.android.core.common.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageReferenceTest {

    @Test
    fun `bare object key is returned as-is`() {
        assertEquals(
            "core/letters/1712-ab12/surat.pdf",
            StorageReference.toObjectKey("core/letters/1712-ab12/surat.pdf")
        )
    }

    @Test
    fun `already-routed reference drops the download prefix`() {
        assertEquals(
            "core/letters/1712-ab12/surat.pdf",
            StorageReference.toObjectKey("/api/files/core/letters/1712-ab12/surat.pdf")
        )
    }

    @Test
    fun `absolute cdn url keeps only the key`() {
        assertEquals(
            "core/letters/1712-ab12/surat.pdf",
            StorageReference.toObjectKey("https://cdn01-sgp.janjianaja.net/core/letters/1712-ab12/surat.pdf")
        )
    }

    @Test
    fun `legacy cdn host is treated the same way`() {
        assertEquals(
            "core/letters/1770170482069-65d269faaf9898a9/images.jpeg",
            StorageReference.toObjectKey(
                "https://janjianaja.sgp1.cdn.digitaloceanspaces.com/core/letters/1770170482069-65d269faaf9898a9/images.jpeg"
            )
        )
    }

    @Test
    fun `signature query string is not part of the key`() {
        assertEquals(
            "core/letters/1712-ab12/surat.pdf",
            StorageReference.toObjectKey("core/letters/1712-ab12/surat.pdf?X-Amz-Signature=abc")
        )
    }

    @Test
    fun `blank reference has no key`() {
        assertNull(StorageReference.toObjectKey("   "))
    }

    @Test
    fun `letters submissions ijazah and temp are private`() {
        assertTrue(StorageReference.isPrivate("core/letters/1712-ab12/surat.pdf"))
        assertTrue(StorageReference.isPrivate("core/submissions/1712-ab12/tugas.pdf"))
        assertTrue(StorageReference.isPrivate("core/alumni/ijazah/1712-ab12/ijazah.pdf"))
        assertTrue(StorageReference.isPrivate("temp/1712-ab12/staged.pdf"))
        // A punch selfie or an Izin photo: minors' faces, private on the server (SG-127).
        assertTrue(StorageReference.isPrivate("core/staging/attendance/1712-ab12/bukti.jpg"))
    }

    @Test
    fun `every E-Surat folder Core keeps private is private here too`() {
        listOf(
            "violations",
            "incoming-letters",
            "dispositions",
            "outgoing-letters",
            "outgoing-letter-drafts",
            "data-requests",
            "data-request-forms",
        ).forEach { folder ->
            assertTrue(folder, StorageReference.isPrivate("core/$folder/user1.ab12/scan.jpg"))
        }
    }

    @Test
    fun `a folder that only ends like a private one stays public`() {
        assertFalse(StorageReference.isPrivate("core/posts/incoming-letters-banner/cover.jpg"))
    }

    @Test
    fun `multi-segment tenant prefix does not hide the private folder`() {
        assertTrue(StorageReference.isPrivate("core/dev/letters/1712-ab12/surat.pdf"))
    }

    @Test
    fun `public folders stay public`() {
        assertFalse(StorageReference.isPrivate("core/avatars/1712-ab12/foto.jpg"))
        assertFalse(StorageReference.isPrivate("core/achievements/1712-ab12/piagam.jpg"))
    }

    @Test
    fun `a private key stays private through every reference shape`() {
        assertTrue(StorageReference.isPrivate("/api/files/core/letters/1712-ab12/surat.pdf"))
        assertTrue(
            StorageReference.isPrivate("https://cdn01-sgp.janjianaja.net/core/letters/1712-ab12/surat.pdf")
        )
    }
}
