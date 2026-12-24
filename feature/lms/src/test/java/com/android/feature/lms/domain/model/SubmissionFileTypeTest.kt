package com.android.feature.lms.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gate a picked file passes before a single byte is uploaded.
 *
 * `fileType` is a strict enum on `POST /presigned`, so anything outside [SubmissionFileType.ALLOWED]
 * is a 400 after a pointless round trip. The list is duplicated here on purpose: it is a contract
 * with the server (`allowedMimeTypes` in Core's `presigned.ts`), and a silent edit here should surface
 * as a failing test rather than as a rejected upload in a student's hands.
 */
class SubmissionFileTypeTest {

    @Test
    fun `the accepted set is exactly what the presign endpoint takes`() {
        assertEquals(
            listOf(
                "image/jpeg",
                "image/png",
                "image/webp",
                "application/pdf",
                "text/csv",
                "application/vnd.ms-excel",
                XLSX,
                "application/msword",
                DOCX,
                "application/vnd.ms-powerpoint",
                PPTX,
                "application/zip",
                "audio/mpeg",
                "audio/mp4",
                "video/mp4",
                "video/webm",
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

    @Test
    fun `capitals and a parameter do not change the type`() {
        assertEquals("image/jpeg", SubmissionFileType.resolve("IMAGE/JPG", "foto.jpg"))
        assertEquals("image/png", SubmissionFileType.resolve("IMAGE/PNG", "foto.png"))
        assertEquals("text/csv", SubmissionFileType.resolve("text/csv; charset=utf-8", "nilai.csv"))
    }

    @Test
    fun `an already-canonical type is returned untouched`() {
        assertEquals("application/pdf", SubmissionFileType.normalize("application/pdf"))
        assertEquals("", SubmissionFileType.normalize(""))
    }

    @Test
    fun `every accepted type is taken as reported, whatever the file is called`() {
        for (type in SubmissionFileType.ALLOWED) {
            assertEquals(type, SubmissionFileType.resolve(type, "tugas"))
            assertEquals(type, SubmissionFileType.resolve(type, null))
        }
    }

    @Test
    fun `a type the server does not take is refused, even under an accepted name`() {
        for (type in listOf("application/x-msdownload", "text/plain", "image/heic", "audio/ogg", "video/x-matroska")) {
            assertNull(type, SubmissionFileType.resolve(type, "tugas.pdf"))
        }
    }

    /** Files from a chat app or a download often come without a type, so the name has to say it. */
    @Test
    fun `without a useful type the name decides`() {
        val byName = mapOf(
            "foto.jpg" to "image/jpeg",
            "foto.JPEG" to "image/jpeg",
            "foto.png" to "image/png",
            "foto.webp" to "image/webp",
            "tugas.pdf" to "application/pdf",
            "nilai.csv" to "text/csv",
            "nilai.xls" to "application/vnd.ms-excel",
            "nilai.xlsx" to XLSX,
            "tugas.doc" to "application/msword",
            "Tugas Akhir.v2.DOCX" to DOCX,
            "tugas.ppt" to "application/vnd.ms-powerpoint",
            "tugas.pptx" to PPTX,
            "tugas.zip" to "application/zip",
            "rekaman.mp3" to "audio/mpeg",
            "rekaman.m4a" to "audio/mp4",
            "video.mp4" to "video/mp4",
            "video.webm" to "video/webm",
        )
        assertEquals("every accepted type has a name", SubmissionFileType.ALLOWED.toSet(), byName.values.toSet())
        for ((name, type) in byName) {
            for (reported in listOf("application/octet-stream", "", null)) {
                assertEquals("$name as $reported", type, SubmissionFileType.resolve(reported, name))
            }
        }
        for (name in listOf("tugas.exe", "tugas", "pdf", "", null)) {
            assertNull("$name", SubmissionFileType.resolve("application/octet-stream", name))
        }
    }

    @Test
    fun `the names phones use for an accepted type are understood`() {
        assertEquals("text/csv", SubmissionFileType.resolve("text/comma-separated-values", "nilai.csv"))
        assertEquals("application/zip", SubmissionFileType.resolve("application/x-zip-compressed", "tugas.zip"))
        assertEquals("audio/mpeg", SubmissionFileType.resolve("audio/mp3", "rekaman.mp3"))
        assertEquals("audio/mp4", SubmissionFileType.resolve("audio/x-m4a", "rekaman.m4a"))
    }

    /** The server compares the first bytes with the type, so a wrong one is refused after the upload (E-100026). */
    @Test
    fun `an m4a reported as mp3 and an office file reported as zip go by their name`() {
        assertEquals("audio/mp4", SubmissionFileType.resolve("audio/mpeg", "rekaman.m4a"))
        assertEquals(DOCX, SubmissionFileType.resolve("application/zip", "tugas.docx"))
        assertEquals(PPTX, SubmissionFileType.resolve("application/x-zip-compressed", "tugas.pptx"))

        assertEquals("audio/mpeg", SubmissionFileType.resolve("audio/mpeg", "rekaman.mp3"))
        assertEquals("a ZIP is no PDF", "application/zip", SubmissionFileType.resolve("application/zip", "tugas.pdf"))
    }

    /** The picker hides what is not listed, so a file the app would take has to be listed as it is reported. */
    @Test
    fun `the picker also offers the other names and files without a type`() {
        val offered = SubmissionFileType.PICKER_TYPES
        assertTrue(offered.containsAll(SubmissionFileType.ALLOWED))
        assertTrue(
            offered.containsAll(listOf("text/comma-separated-values", "audio/x-m4a", "application/octet-stream")),
        )
        for (type in offered - "application/octet-stream") {
            assertNotNull(type, SubmissionFileType.resolve(type, "tugas"))
        }
    }

    /** The server's `maxSizeByType.SUBMISSION`, checked client-side so an oversized pick fails instantly. */
    @Test
    fun `the size and count limits match the ones the server enforces`() {
        assertEquals(20L * 1024 * 1024, SubmissionFileType.MAX_SIZE_BYTES)
        assertEquals("20MB", SubmissionFileType.MAX_SIZE_LABEL)
        assertEquals(10L * 1024 * 1024, SubmissionFileType.MAX_AUDIO_SIZE_BYTES)
        assertEquals("10MB", SubmissionFileType.MAX_AUDIO_SIZE_LABEL)
        assertEquals(10, SubmissionFileType.MAX_ATTACHMENTS)
    }

    @Test
    fun `the human-facing label names every accepted format`() {
        assertEquals(
            "PDF, Word, Excel, PowerPoint, CSV, ZIP, gambar (JPG, PNG, WEBP), audio (MP3, M4A), atau video (MP4, WEBM)",
            SubmissionFileType.LABEL,
        )
    }

    private companion object {
        const val DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        const val PPTX = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    }
}
