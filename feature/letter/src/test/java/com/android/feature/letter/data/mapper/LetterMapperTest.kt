package com.android.feature.letter.data.mapper

import com.android.feature.letter.attachmentDto
import com.android.feature.letter.data.remote.dto.LetterActionRequest
import com.android.feature.letter.data.remote.dto.LetterDetailResponse
import com.android.feature.letter.data.remote.dto.LetterResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.data.remote.dto.ListRecipientsResponse
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.historyDetailItem
import com.android.feature.letter.historyItem
import com.android.feature.letter.letterAttachment
import com.android.feature.letter.resultDetail
import com.android.feature.letter.resultLetter
import com.android.feature.letter.resultListRecipients
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two request contracts, and what the response side quietly drops.
 *
 * Create and RESUBMIT do not send the same body on purpose: `LetterActionRequest` carries neither
 * `letterType` nor `isPrinted`, and an empty attachment list is sent as `null` rather than `[]` so
 * Gson omits the key and the server leaves the letter's existing files alone. Those are the two
 * rules a refactor is most likely to "tidy" into a bug, so they are pinned on the serialised JSON
 * rather than on the Kotlin object.
 */
class LetterMapperTest {

    private val gson = GsonBuilder().registerTypeAdapterFactory(PatchableTypeAdapterFactory()).create()

    private fun createLetter(
        attachments: List<LetterAttachment> = listOf(letterAttachment()),
    ) = CreateLetter(
        beginDate = "2026-08-28T07:00:00.000Z",
        reason = "Mengikuti lomba olimpiade sains tingkat provinsi",
        recipientIds = listOf("user-2", "user-3"),
        attachments = attachments,
        endDate = "2026-08-29T15:30:00.000Z",
        subject = "Permohonan Dispensasi",
        isPrinted = true,
        letterType = "DISPENSATION",
    )

    private fun letterActions(
        attachments: List<LetterAttachment> = listOf(letterAttachment()),
        actions: String = "RESUBMIT",
    ) = LetterActions(
        beginDate = "2026-08-28T07:00:00.000Z",
        reason = "Mengikuti lomba olimpiade sains tingkat provinsi",
        recipientIds = listOf("user-2"),
        attachments = attachments,
        endDate = "2026-08-29T15:30:00.000Z",
        subject = "Permohonan Dispensasi",
        isPrinted = true,
        letterType = "DISPENSATION",
        actions = actions,
    )

    // ---- toRequest(CreateLetter) ----

    @Test
    fun `creating a letter sends every field the form collected`() {
        val request = LetterMapper.toRequest(createLetter())

        assertEquals("2026-08-28T07:00:00.000Z", request.beginDate)
        assertEquals("2026-08-29T15:30:00.000Z", request.endDate)
        assertEquals("Mengikuti lomba olimpiade sains tingkat provinsi", request.reason)
        assertEquals("Permohonan Dispensasi", request.subject)
        assertEquals("DISPENSATION", request.letterType)
        assertEquals(listOf("user-2", "user-3"), request.recipientIds)
        assertEquals(true, request.isPrinted)
    }

    @Test
    fun `a create attachment travels as its type and key`() {
        val request = LetterMapper.toRequest(
            createLetter(
                attachments = listOf(
                    letterAttachment(type = "PHOTO", key = "letters/staged/a.jpg"),
                    letterAttachment(type = "DOCUMENT", key = "letters/staged/b.pdf"),
                )
            )
        )

        assertEquals(2, request.attachments?.size)
        assertEquals("PHOTO", request.attachments?.get(0)?.type)
        assertEquals("letters/staged/a.jpg", request.attachments?.get(0)?.key)
        assertEquals("DOCUMENT", request.attachments?.get(1)?.type)
        assertEquals("letters/staged/b.pdf", request.attachments?.get(1)?.key)
    }

    @Test
    fun `an empty create form still sends an empty attachment list`() {
        // Create *requires* an attachment (the ViewModel refuses to submit without one), so the
        // mapper has no reason to omit the key the way RESUBMIT does — and does not.
        val request = LetterMapper.toRequest(createLetter(attachments = emptyList()))

        assertEquals(emptyList<Any>(), request.attachments)
    }

    // ---- toRequest(LetterActions) ----

    @Test
    fun `a resubmit with no attachments omits the key rather than sending an empty list`() {
        val request = LetterMapper.toRequest(letterActions(attachments = emptyList()))

        // `[]` would be rejected — RESUBMIT's attachments field is optional with minItems 1 when
        // present. null is what makes Gson drop the key so the server keeps the existing files.
        assertNull(request.attachments)
        assertFalse(
            "an omitted attachments key must not reach the wire at all",
            gson.toJson(request).contains("attachments")
        )
    }

    @Test
    fun `a resubmit that does carry attachments maps them`() {
        val request = LetterMapper.toRequest(
            letterActions(attachments = listOf(letterAttachment(type = "PHOTO", key = "letters/staged/a.jpg")))
        )

        assertEquals(1, request.attachments?.size)
        assertEquals("PHOTO", request.attachments?.get(0)?.type)
        assertEquals("letters/staged/a.jpg", request.attachments?.get(0)?.key)
        assertTrue(gson.toJson(request).contains("\"key\":\"letters/staged/a.jpg\""))
    }

    @Test
    fun `the domain's actions lands on the body's action`() {
        val request = LetterMapper.toRequest(letterActions(actions = "RESUBMIT"))

        assertEquals("RESUBMIT", request.action)
        assertTrue(gson.toJson(request).contains("\"action\":\"RESUBMIT\""))
    }

    @Test
    fun `a resubmit body carries neither letterType nor isPrinted`() {
        val request = LetterMapper.toRequest(letterActions())
        val json = gson.toJson(request)

        // `LetterActions` has both, and `LetterReviseContent` renders a print toggle wired to
        // `updateIsPrinted` — but the request type has no field for either, so on resubmit that
        // toggle never leaves the device.
        val fields = LetterActionRequest::class.java.declaredFields.map { it.name }
        assertFalse("letterType is not part of the resubmit contract", fields.contains("letterType"))
        assertFalse("isPrinted is not part of the resubmit contract", fields.contains("isPrinted"))
        assertFalse(json.contains("letterType"))
        assertFalse(json.contains("isPrinted"))
    }

    // ---- the response side ----

    @Test
    fun `a letter response with no result maps to null on all three routes`() {
        assertNull(LetterMapper.toDomain(LetterResponse(result = null, success = true)))
        assertNull(LetterMapper.toLetterDetail(LetterResponse(result = null, success = true)))
        assertNull(LetterMapper.toDomain(LetterDetailResponse(result = null, success = true)))
    }

    @Test
    fun `a list with no result is empty rather than a throw`() {
        assertEquals(emptyList<Any>(), LetterMapper.toDomainList(LettersResponse(result = null)))
        assertEquals(
            emptyList<Any>(),
            LetterMapper.toDomainListRecipients(ListRecipientsResponse(result = null))
        )
    }

    @Test
    fun `a letter carries its own fields across`() {
        val letter = LetterMapper.toDomain(LetterResponse(result = resultLetter(), success = true))

        assertNotNull(letter)
        assertEquals("letter-1", letter!!.id)
        assertEquals("Permohonan Dispensasi", letter.subject)
        assertEquals("DISPENSATION", letter.letterType)
        assertEquals("PENDING", letter.status)
        assertEquals("2026-08-27T08:30:00.000Z", letter.createdAt)
        assertEquals(listOf("user-2"), letter.recipientIds)
        assertEquals(true, letter.isPrinted)
        // The list card shows a name, not the whole reviewer record.
        assertEquals("Sri Wahyuni", letter.reviewer)
    }

    @Test
    fun `a detail carries the people and the published result across`() {
        val detail = LetterMapper.toDomain(LetterDetailResponse(result = resultDetail(), success = true))

        assertNotNull(detail)
        assertEquals("421/SMA-1/VIII/2026", detail!!.letterNumber)
        assertEquals("letters/result/surat-dispensasi.pdf", detail.letterResult)
        assertEquals("Fauzan", detail.applicant?.name)
        assertEquals("Sri Wahyuni", detail.reviewer?.name)
        assertEquals(listOf("Budi Santoso"), detail.recipients?.map { it.name })
    }

    // ---- what the mapper drops ----

    @Test
    fun `a letter attachment missing its type is dropped`() {
        val letter = LetterMapper.toDomain(
            LetterResponse(
                result = resultLetter(
                    attachments = listOf(attachmentDto(type = null), attachmentDto(key = "letters/ok.pdf"))
                ),
                success = true,
            )
        )

        assertEquals(listOf("letters/ok.pdf"), letter?.attachments?.map { it.key })
    }

    @Test
    fun `a letter attachment missing its key is dropped`() {
        val letter = LetterMapper.toDomain(
            LetterResponse(
                result = resultLetter(
                    attachments = listOf(attachmentDto(key = null), attachmentDto(key = "letters/ok.pdf"))
                ),
                success = true,
            )
        )

        assertEquals(listOf("letters/ok.pdf"), letter?.attachments?.map { it.key })
    }

    @Test
    fun `a history entry's half-written attachment vanishes the same way`() {
        // The timeline renders whatever survives, so a half-written attachment record disappears
        // from the entry instead of showing an error next to it.
        val fromList = LetterMapper.toLetterDetail(
            LetterResponse(
                result = resultLetter(
                    history = listOf(
                        historyItem(attachments = listOf(attachmentDto(type = null), attachmentDto()))
                    )
                ),
                success = true,
            )
        )
        val fromDetail = LetterMapper.toDomain(
            LetterDetailResponse(
                result = resultDetail(
                    history = listOf(
                        historyDetailItem(attachments = listOf(attachmentDto(key = null), attachmentDto()))
                    )
                ),
                success = true,
            )
        )

        assertEquals(1, fromList?.history?.first()?.attachments?.size)
        assertEquals(1, fromDetail?.history?.first()?.attachments?.size)
    }

    @Test
    fun `a null entry inside the history list is dropped`() {
        val detail = LetterMapper.toDomain(
            LetterDetailResponse(
                result = resultDetail(history = listOf(null, historyDetailItem(status = "APPROVED"))),
                success = true,
            )
        )

        assertEquals(listOf("APPROVED"), detail?.history?.map { it.status })
    }

    @Test
    fun `a null recipient is dropped rather than throwing`() {
        val recipients = LetterMapper.toDomainListRecipients(
            ListRecipientsResponse(result = listOf(null, resultListRecipients()), success = true)
        )

        assertEquals(listOf("user-2"), recipients.map { it.id })
    }

    // ---- the two history shapes, and their order ----

    @Test
    fun `the list and detail history shapes produce the same History`() {
        val fromList = LetterMapper.toLetterDetail(
            LetterResponse(result = resultLetter(history = listOf(historyItem())), success = true)
        )
        val fromDetail = LetterMapper.toDomain(
            LetterDetailResponse(result = resultDetail(history = listOf(historyDetailItem())), success = true)
        )

        assertEquals(fromList?.history, fromDetail?.history)
    }

    @Test
    fun `history order is passed through untouched`() {
        // Nothing sorts by timestamp — and `LetterHistoryTimeline` treats the LAST element as the
        // live one (the pulse, the filled circle, the coloured label). So the client trusts the
        // server's ordering completely, out-of-order timestamps included.
        val detail = LetterMapper.toDomain(
            LetterDetailResponse(
                result = resultDetail(
                    history = listOf(
                        historyDetailItem(status = "APPROVED", timestamp = "2026-08-29T10:00:00.000Z"),
                        historyDetailItem(status = "PENDING", timestamp = "2026-08-27T08:30:00.000Z"),
                        historyDetailItem(status = "PROCESS", timestamp = "2026-08-28T09:00:00.000Z"),
                    )
                ),
                success = true,
            )
        )

        assertEquals(listOf("APPROVED", "PENDING", "PROCESS"), detail?.history?.map { it.status })
        assertEquals("PROCESS", detail?.history?.last()?.status)
    }

    @Test
    fun `an entry's legacy single attachment key survives alongside the list`() {
        val detail = LetterMapper.toDomain(
            LetterDetailResponse(
                result = resultDetail(
                    history = listOf(historyDetailItem(attachment = "letters/result/legacy.pdf"))
                ),
                success = true,
            )
        )

        assertEquals("letters/result/legacy.pdf", detail?.history?.first()?.attachment)
    }
}
