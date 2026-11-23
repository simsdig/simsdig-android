package com.android.feature.letter.data.mapper

import com.android.feature.letter.OUTGOING_SHARED_JSON
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.outgoingSharedEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** `GET /outgoing-letters?view=SHARED` rows as shared documents. */
class SharedDocumentMapperTest {

    private val rows = outgoingSharedEnvelope(OUTGOING_SHARED_JSON).result!!.filterNotNull()
        .mapNotNull(OutgoingLetterMapper::toSharedDocument)

    @Test
    fun `a signed letter maps its number, date, type, file, validity and completion`() {
        val doc = rows.first { it.id == "ol-9" }

        assertEquals("Undangan rapat", doc.subject)
        assertEquals("421/001/SMAN1SMR/2026", doc.number)
        assertEquals("2026-11-20", doc.letterDate)
        assertEquals("Surat Undangan", doc.typeName)
        assertEquals("outgoing/signed.pdf", doc.signedFileKey)
        assertEquals(LetterValidity.VALID, doc.validity)
        assertEquals("2026-11-21T03:00:00.000Z", doc.completedAt)
    }

    @Test
    fun `a blank number or file key is null and an invalid letter says so`() {
        val doc = rows.first { it.id == "ol-10" }

        assertNull(doc.number)
        assertNull(doc.signedFileKey)
        assertEquals(LetterValidity.INVALID, doc.validity)
    }

    @Test
    fun `a bare row keeps empty text and an unknown validity is null`() {
        val doc = rows.first { it.id == "ol-11" }

        assertEquals("", doc.subject)
        assertEquals("", doc.typeName)
        assertNull(doc.validity)
        assertNull(doc.completedAt)
    }

    @Test
    fun `a row without an id is dropped`() {
        assertEquals(listOf("ol-9", "ol-10", "ol-11"), rows.map { it.id })
    }
}
