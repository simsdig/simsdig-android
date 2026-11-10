package com.android.feature.lms.domain.model

import com.android.feature.lms.attachment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which attachments open in the in-app preview; every other file is handed to another app (SG-458). */
class AttachmentPreviewTypeTest {

    @Test
    fun `images and pdfs are previewed in the app`() {
        assertTrue(attachment(name = "foto.jpg", mimeType = "image/jpeg").isPreviewable)
        assertTrue(attachment(name = "modul.pdf", mimeType = "application/pdf").isPreviewable)
    }

    /** Older rows carry no mime type: the name alone decides. */
    @Test
    fun `the file name alone is enough when the mime type is missing`() {
        assertTrue(attachment(name = "Modul.PDF", mimeType = "").isPreviewable)
        assertTrue(attachment(name = "denah.png", mimeType = "").isPreviewable)
    }

    @Test
    fun `office files and other types go to another app`() {
        listOf("materi.docx", "lama.doc", "nilai.xlsx", "bab-1.pptx", "absen.csv", "arsip.zip", "rekaman.mp3")
            .forEach { assertFalse(it, attachment(name = it, mimeType = "").isPreviewable) }
    }

    @Test
    fun `a link is never previewed whatever its name ends in`() {
        assertFalse(attachment(name = "modul.pdf", kind = AttachmentKind.LINK, mimeType = "").isPreviewable)
    }
}
