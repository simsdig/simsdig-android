package com.android.feature.lms.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gate a picked file passes before a single byte is uploaded.
 *
 * `fileType` is a strict enum on `POST /presigned`, so anything outside [SubmissionFileType.ALLOWED]
 * is a 400 after a pointless round trip. The list is duplicated here on purpose: it is a contract
 * with the server, and a silent edit to either side should surface as a failing test rather than as
 * a rejected upload in a student's hands.
 */
class SubmissionFileTypeTest {

    @Test
    fun `the accepted set is exactly what the presign endpoint takes`() {
        assertEquals(
            listOf(
                "application/pdf",
                "image/jpeg",
                "image/png",
                "image/webp",
                "text/csv",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            ),
            SubmissionFileType.ALLOWED,
        )
    }

    /** Some content providers hand back `image/jpg`; the server only knows `image/jpeg`. */
    @Test
    fun `a provider alias is canonicalized to the type the server knows`() {
        assertEquals("image/jpeg", SubmissionFileType.normalize("image/jpg"))
        assertEquals("image/jpeg", SubmissionFileType.normalize("image/pjpeg"))
    }

    /**
     * The asymmetry worth pinning: `normalize` lowercases the input **only to look up an alias** and
     * returns the original otherwise. So an uppercase MIME with an alias is rescued, and an uppercase
     * MIME without one comes back uppercase and then fails [SubmissionFileType.isAllowed] against
     * the lowercase list — a PNG picked from a provider that shouts is refused, a JPG is not.
     */
    @Test
    fun `an uppercase mime survives only when it happens to have an alias`() {
        assertEquals("image/jpeg", SubmissionFileType.normalize("IMAGE/JPG"))
        assertTrue(SubmissionFileType.isAllowed("IMAGE/JPG"))

        assertEquals("IMAGE/PNG", SubmissionFileType.normalize("IMAGE/PNG"))
        assertFalse(SubmissionFileType.isAllowed("IMAGE/PNG"))
    }

    @Test
    fun `an already-canonical type is returned untouched`() {
        assertEquals("application/pdf", SubmissionFileType.normalize("application/pdf"))
        assertEquals("", SubmissionFileType.normalize(""))
    }

    @Test
    fun `every accepted type answers true and an unrelated one answers false`() {
        SubmissionFileType.ALLOWED.forEach { assertTrue(it, SubmissionFileType.isAllowed(it)) }

        assertFalse(SubmissionFileType.isAllowed("application/zip"))
        assertFalse(SubmissionFileType.isAllowed("video/mp4"))
        assertFalse(SubmissionFileType.isAllowed(""))
    }

    /** The server's `maxSizeByType.SUBMISSION`, checked client-side so an oversized pick fails instantly. */
    @Test
    fun `the size and count limits match the ones the server enforces`() {
        assertEquals(20L * 1024 * 1024, SubmissionFileType.MAX_SIZE_BYTES)
        assertEquals("20MB", SubmissionFileType.MAX_SIZE_LABEL)
        assertEquals(10, SubmissionFileType.MAX_ATTACHMENTS)
    }

    @Test
    fun `the human-facing label names every accepted format`() {
        assertEquals("PDF, JPG, PNG, WEBP, CSV, atau Excel", SubmissionFileType.LABEL)
    }
}
