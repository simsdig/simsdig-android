package com.android.feature.letter.ui.outgoing.detail

import com.android.feature.letter.data.mapper.OutgoingLetterMapper
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.outgoingCan
import com.android.feature.letter.outgoingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the signed-letter card reads off a detail, including the thin one a shared reader gets. */
class OutgoingSignedLetterTest {

    private val signed = DispositionFile(DispositionFileType.DOCUMENT, "outgoing/signed.pdf")

    private fun sharedReaderDetail(validity: LetterValidity?) = OutgoingLetterDetail(
        item = outgoingItem(status = OutgoingLetterStatus.COMPLETED).copy(signedFile = signed, validity = validity),
        body = "",
        draftFile = null,
        versions = emptyList(),
        events = emptyList(),
        can = outgoingCan(),
    )

    @Test
    fun `a shared reader's detail has the signed file and nothing else to draw`() {
        val detail = sharedReaderDetail(LetterValidity.VALID)

        assertEquals("outgoing/signed.pdf", detail.signedFile?.key)
        assertTrue(detail.versions.isEmpty())
        assertTrue(detail.events.isEmpty())
        assertNull(detail.draftFile)
        assertNull(detail.lastReturnNote)
    }

    @Test
    fun `the validity of the signed letter reaches the detail item`() {
        assertEquals(LetterValidity.INVALID, sharedReaderDetail(LetterValidity.INVALID).item.validity)
        assertNull(sharedReaderDetail(null).item.validity)
    }

    @Test
    fun `the list item mapper reads validity from the payload`() {
        val dto = com.android.feature.letter.outgoingEnvelope(
            """{"result": {"id": "ol-1", "status": "COMPLETED", "validity": "INVALID",
                "signedFile": {"type": "DOCUMENT", "key": "outgoing/signed.pdf"}}}"""
        ).result!!

        val item = OutgoingLetterMapper.toListItem(dto)

        assertEquals(LetterValidity.INVALID, item.validity)
        assertEquals("outgoing/signed.pdf", item.signedFile?.key)
        assertNull(OutgoingLetterMapper.toListItem(com.android.feature.letter.outgoingEnvelope("""{"result": {"id": "x"}}""").result!!).validity)
    }
}
