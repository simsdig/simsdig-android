package com.android.feature.letter.data.mapper

import com.android.feature.letter.OUTGOING_DETAIL_JSON
import com.android.feature.letter.OUTGOING_LIST_JSON
import com.android.feature.letter.OUTGOING_ROLES_JSON
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingEventKind
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingSource
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.model.outgoing.VersionReason
import com.android.feature.letter.outgoingEnvelope
import com.android.feature.letter.outgoingListEnvelope
import com.android.feature.letter.outgoingRolesEnvelope
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutgoingLetterMapperTest {

    private val detail = OutgoingLetterMapper.toDetail(outgoingEnvelope(OUTGOING_DETAIL_JSON).result!!)

    @Test
    fun `the detail maps the row, the body and the capabilities`() {
        assertEquals("ol-1", detail.id)
        assertEquals(OutgoingLetterStatus.RETURNED_BY_COORDINATOR, detail.status)
        assertEquals(OutgoingSource.SCHOOL_INITIATIVE, detail.item.source)
        assertEquals("Surat Undangan", detail.item.letterTypeName)
        assertEquals("Bu Sari", detail.item.createdBy?.name)
        assertNull(detail.item.number)
        assertTrue(detail.body.contains("{{surat.nomor}}"))
        assertEquals("outgoing/draft.pdf", detail.draftFile?.key)
        assertTrue(detail.can.review)
        assertTrue(detail.can.cancel)
        assertFalse(detail.can.decide)
    }

    @Test
    fun `versions run oldest first, the null is dropped and a blank note becomes null`() {
        assertEquals(listOf(1, 2), detail.versions.map { it.number })
        assertEquals(VersionReason.SUBMITTED, detail.versions[0].reason)
        assertNull(detail.versions[0].note)
        assertEquals("outgoing/v1.pdf", detail.versions[0].file?.key)
        assertEquals(VersionReason.COORDINATOR_NOTE, detail.versions[1].reason)
        assertEquals("Pak Koordinator", detail.versions[1].author?.name)
    }

    @Test
    fun `events run oldest first and an unknown kind survives`() {
        assertEquals(listOf("e-1", "e-2", "e-3"), detail.events.map { it.id })
        assertEquals(OutgoingEventKind.RETURNED, detail.events[1].kind)
        assertEquals(2, detail.events[1].versionNumber)
        assertEquals(OutgoingEventKind.UNKNOWN, detail.events[2].kind)
        assertNull(detail.events[2].actor)
    }

    @Test
    fun `a returned letter shows the note of its newest return`() {
        assertEquals("Tanggal rapat belum benar", detail.lastReturnNote)
    }

    @Test
    fun `a letter that is no longer returned has no return note`() {
        val approved = detail.copy(item = detail.item.copy(status = OutgoingLetterStatus.APPROVED))
        assertNull(approved.lastReturnNote)
    }

    @Test
    fun `an absent can block is all false and absent roles are no roles`() {
        val bare = OutgoingLetterMapper.toDetail(
            outgoingEnvelope("""{"success":true,"result":{"id":"ol-2","status":"BRAND_NEW"}}""").result!!,
        )
        assertEquals(OutgoingLetterStatus.UNKNOWN, bare.status)
        assertFalse(bare.can.review || bare.can.decide || bare.can.cancel)
        assertTrue(bare.versions.isEmpty() && bare.events.isEmpty())

        val roles = OutgoingLetterMapper.toRoles(null)
        assertFalse(roles.tu || roles.principal || roles.coordinator || roles.watch || roles.drafter)
    }

    @Test
    fun `roles read the flags and treat a null flag as false`() {
        val roles = OutgoingLetterMapper.toRoles(outgoingRolesEnvelope(OUTGOING_ROLES_JSON).result)
        assertTrue(roles.principal)
        assertFalse(roles.watch)
        assertFalse(roles.coordinator)
    }

    @Test
    fun `a list drops a null row and a row without an id`() {
        val rows = outgoingListEnvelope(OUTGOING_LIST_JSON).result!!.filterNotNull().mapNotNull(OutgoingLetterMapper::toNavigableListItem)
        assertEquals(listOf("ol-1"), rows.map { it.id })
        assertEquals(OutgoingSource.DISPOSITION_REPLY, rows.single().source)
        assertEquals(OutgoingLetterStatus.AWAITING_REVIEW, rows.single().status)
    }

    @Test
    fun `the enums read their wire names, fall back to UNKNOWN and carry Indonesian labels`() {
        assertEquals(OutgoingLetterStatus.AWAITING_APPROVAL, OutgoingLetterStatus.from("AWAITING_APPROVAL"))
        assertEquals(OutgoingLetterStatus.UNKNOWN, OutgoingLetterStatus.from(null))
        assertEquals("Menunggu persetujuan", OutgoingLetterStatus.AWAITING_APPROVAL.label)
        assertTrue(OutgoingLetterStatus.RETURNED_BY_PRINCIPAL.isReturned)
        assertFalse(OutgoingLetterStatus.REJECTED.isReturned)
        assertEquals(OutgoingSource.UNKNOWN, OutgoingSource.from("X"))
        assertEquals(VersionReason.PRINCIPAL_NOTE, VersionReason.from("PRINCIPAL_NOTE"))
        assertTrue(VersionReason.COORDINATOR_CORRECTION.isReturn)
        assertFalse(VersionReason.SUBMITTED.isReturn)
        assertEquals(OutgoingEventKind.APPROVED, OutgoingEventKind.from("APPROVED"))
        assertEquals("Diteruskan ke kepsek", OutgoingEventKind.FORWARDED.label)
    }

    private val gson = Gson()

    @Test
    fun `a forward without a note leaves the key out, with a note it is trimmed`() {
        assertEquals("""{"action":"FORWARD"}""", gson.toJson(OutgoingLetterMapper.toReviewRequest(ReviewAction.Forward())))
        assertEquals("""{"action":"FORWARD"}""", gson.toJson(OutgoingLetterMapper.toReviewRequest(ReviewAction.Forward("   "))))
        assertEquals(
            """{"action":"FORWARD","note":"ok"}""",
            gson.toJson(OutgoingLetterMapper.toReviewRequest(ReviewAction.Forward(" ok "))),
        )
    }

    @Test
    fun `a return always carries its trimmed note`() {
        assertEquals(
            """{"action":"RETURN","note":"Perbaiki"}""",
            gson.toJson(OutgoingLetterMapper.toReviewRequest(ReviewAction.Return(" Perbaiki "))),
        )
        assertEquals(
            """{"action":"RETURN","note":"Perbaiki"}""",
            gson.toJson(OutgoingLetterMapper.toDecisionRequest(DecisionAction.Return("Perbaiki "))),
        )
    }

    @Test
    fun `the decision actions use the server constants`() {
        assertEquals("""{"action":"APPROVE"}""", gson.toJson(OutgoingLetterMapper.toDecisionRequest(DecisionAction.Approve())))
        assertEquals(
            """{"action":"REJECT","note":"Tidak sesuai"}""",
            gson.toJson(OutgoingLetterMapper.toDecisionRequest(DecisionAction.Reject("Tidak sesuai"))),
        )
    }
}
