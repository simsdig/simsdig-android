package com.android.feature.lms.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class AttachmentHandOffTest {

    /** DownloadManager refuses a destination with a path separator in its name. */
    @Test
    fun `a download name loses path separators and a blank name falls back`() {
        assertEquals("bab_1_tugas.docx", downloadName("bab/1\\tugas.docx"))
        assertEquals("Lampiran", downloadName("  "))
    }

    /** An `https://` URL with no type only matches the browser; the type is what lets Word answer. */
    @Test
    fun `the stored mime type wins and a missing or generic one falls back to the extension`() {
        val byExtension = mapOf("docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document")

        assertEquals("application/vnd.ms-excel", viewMimeType("application/vnd.ms-excel", "xls", byExtension::get))
        assertEquals(byExtension["docx"], viewMimeType("", "docx", byExtension::get))
        assertEquals(byExtension["docx"], viewMimeType("application/octet-stream", "docx", byExtension::get))
    }

    @Test
    fun `an unknown type still reaches the chooser as any type`() {
        assertEquals("*/*", viewMimeType("", "xyz") { null })
        assertEquals("*/*", viewMimeType("", "") { null })
    }
}
