package com.android.feature.letter.data.mapper

import com.android.feature.letter.LETTER_APPROVALS_JSON
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.letterRequestDetailResponse
import com.android.feature.letter.lettersResponse
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The request-approval side of the letter mapper (SG-497), against a real payload. */
class LetterRequestMapperTest {

    private val detail = LetterMapper.toDomain(letterRequestDetailResponse())!!

    @Test
    fun `the detail maps can, approval status, approver and type name`() {
        assertEquals("letter-9", detail.id)
        assertEquals(ApprovalStatus.PENDING, detail.approvalStatus)
        assertEquals("Waka Kesiswaan", detail.approver?.name)
        assertEquals("Berkelakuan Baik", detail.typeName)
        assertTrue(detail.can!!.approve)
        assertTrue(detail.can!!.decline)
    }

    @Test
    fun `answers follow the type's field order and format booleans, numbers and ranges`() {
        assertEquals(
            listOf(
                "Tujuan" to "Beasiswa",
                "Jumlah rangkap" to "2",
                "Bermaterai" to "Ya",
                "Periode" to "1 Des 2026 - 5 Des 2026",
            ),
            detail.answers,
        )
    }

    @Test
    fun `a field with a null answer, no answer, or a value the type does not declare is left out`() {
        val labels = detail.answers.map { it.first }
        assertFalse("Catatan" in labels)
        assertFalse("Tanpa jawaban" in labels)
        assertFalse(detail.answers.any { it.second == "tidak ada di tipe" })
    }

    @Test
    fun `a false answer reads Tidak`() {
        val json = """{"success":true,"result":{"id":"l","type":{"name":"T","fields":[{"key":"k","label":"Ada"}]},"fieldValues":{"k":false}}}"""
        val result = LetterMapper.toDomain(letterRequestDetailResponse(json))!!
        assertEquals(listOf("Ada" to "Tidak"), result.answers)
    }

    @Test
    fun `the applicant profile carries the violation points`() {
        val profile = detail.applicantProfile!!
        assertEquals("0012345678", profile.nisn)
        assertEquals("XI RPL 1", profile.className)
        assertEquals("ACTIVE", profile.studentStatus)
        assertEquals(15, profile.violationPoints)
        assertNull(profile.graduationYear)
    }

    @Test
    fun `a detail without any of the new blocks maps to the empty defaults`() {
        val old = LetterMapper.toDomain(
            letterRequestDetailResponse("""{"success":true,"result":{"id":"l-1","subject":"S","status":"PENDING"}}"""),
        )!!
        assertNull(old.can)
        assertNull(old.approver)
        assertNull(old.applicantProfile)
        assertNull(old.typeName)
        assertTrue(old.answers.isEmpty())
    }

    @Test
    fun `an absent can flag is false`() {
        val partial = LetterMapper.toDomain(
            letterRequestDetailResponse("""{"success":true,"result":{"id":"l","can":{"approve":true}}}"""),
        )!!
        assertTrue(partial.can!!.approve)
        assertFalse(partial.can!!.decline)
    }

    @Test
    fun `the list names a request by its type definition, or by the legacy type when there is none`() {
        val letters = LetterMapper.toDomainList(lettersResponse(LETTER_APPROVALS_JSON))
        assertEquals("Berkelakuan Baik", letters[0].typeName)
        assertEquals("Fauzan", letters[0].applicantName)
        assertNull(letters[1].typeName)
        assertEquals("DISPENSATION", letters[1].letterType)
    }

    @Test
    fun `the approvals page reads meta, and has more while the pages seen are short of the total`() {
        val page = LetterMapper.toApprovalsPage(lettersResponse(LETTER_APPROVALS_JSON), 1)
        assertEquals(2, page.items.size)
        assertEquals(1, page.page)
        assertEquals(5, page.total)
        assertTrue(page.hasMore)

        val last = LetterMapper.toApprovalsPage(
            lettersResponse(LETTER_APPROVALS_JSON.replace("\"page\": 1", "\"page\": 3").replace("\"total\": 5", "\"total\": 5")),
            3,
        )
        assertFalse(last.hasMore)
    }

    @Test
    fun `an approvals page without meta falls back to the requested page and has no more`() {
        val page = LetterMapper.toApprovalsPage(lettersResponse("""{"success":true,"result":[{"id":"a"}]}"""), 2)
        assertEquals(2, page.page)
        assertFalse(page.hasMore)
        assertNotNull(page.items.single().id)
    }

    private val gson = Gson()

    @Test
    fun `an approval sends APPROVE_REQUEST, leaving a blank note out`() {
        assertEquals("""{"action":"APPROVE_REQUEST"}""", gson.toJson(LetterMapper.toRequest(RequestDecision.Approve())))
        assertEquals("""{"action":"APPROVE_REQUEST"}""", gson.toJson(LetterMapper.toRequest(RequestDecision.Approve("  "))))
        assertEquals(
            """{"action":"APPROVE_REQUEST","note":"Silakan"}""",
            gson.toJson(LetterMapper.toRequest(RequestDecision.Approve(" Silakan "))),
        )
    }

    @Test
    fun `a decline sends REJECT_REQUEST with its trimmed note`() {
        assertEquals(
            """{"action":"REJECT_REQUEST","note":"Poin pelanggaran tinggi"}""",
            gson.toJson(LetterMapper.toRequest(RequestDecision.Decline(" Poin pelanggaran tinggi "))),
        )
    }
}
