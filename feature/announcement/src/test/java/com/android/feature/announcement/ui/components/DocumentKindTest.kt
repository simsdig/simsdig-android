package com.android.feature.announcement.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentKindTest {

    @Test
    fun `the extension is shown in capitals`() {
        assertEquals("PDF", documentKind("jadwal.pdf"))
        assertEquals("XLSX", documentKind("Nilai Kelas X.xlsx"))
    }

    @Test
    fun `a name without a short extension is a Dokumen`() {
        assertEquals("Dokumen", documentKind("jadwal"))
        assertEquals("Dokumen", documentKind("jadwal."))
        assertEquals("Dokumen", documentKind("surat.ditandatangani"))
    }
}
