package com.android.feature.letter.data.mapper

import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.HistoryKind
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.domain.model.request.RevisionItem
import com.android.feature.letter.letterFlowDetailResponse
import com.android.feature.letter.lettersResponse
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The SG-491 blocks of a request (approval, appointment, validity, type, history) and the bodies the form sends. */
class LetterRequestFlowMapperTest {

    // The shared Gson of the app does not serialize nulls, so a null field must be absent from the body.
    private val gson = GsonBuilder().registerTypeAdapterFactory(PatchableTypeAdapterFactory()).create()

    private val detail = LetterMapper.toDomain(letterFlowDetailResponse())!!

    private fun createBody(letter: CreateLetter): JsonObject =
        gson.toJsonTree(LetterMapper.toRequest(letter)).asJsonObject

    private fun resubmitBody(letter: LetterActions): JsonObject =
        gson.toJsonTree(LetterMapper.toRequest(letter)).asJsonObject

    private fun create(
        letterType: String? = null,
        letterTypeId: String? = "ltd-dispensation",
        fieldValues: Map<String, RequestFieldValue> = emptyMap(),
        hours: Hours? = null,
        attachments: List<LetterAttachment> = listOf(LetterAttachment("PHOTO", "k1", "surat")),
        recipientIds: List<String> = listOf("u2"),
    ) = CreateLetter(
        beginDate = "2026-11-21T00:00:00.000Z",
        reason = "Olimpiade",
        recipientIds = recipientIds,
        attachments = attachments,
        endDate = "2026-11-22T00:00:00.000Z",
        subject = "Dispensasi",
        isPrinted = false,
        letterType = letterType,
        letterTypeId = letterTypeId,
        fieldValues = fieldValues,
        hours = hours,
    )

    // ---- detail ----

    @Test
    fun `the detail carries approval, appointment, validity, fulfillment and hours`() {
        assertEquals(ApprovalStatus.APPROVED, detail.approvalStatus)
        assertEquals(
            Appointment("2026-11-20", "08:00", "11:00", "Ijazah asli", "2026-11-27"),
            detail.appointment,
        )
        assertEquals(LetterValidity.INVALID, detail.validity)
        assertEquals(Hours("13:00", "15:00"), detail.hours)
        assertEquals(RequestStage.SCHEDULED, detail.stage)
    }

    @Test
    fun `the detail type keeps its fields and upload requirements`() {
        val type = detail.type!!
        assertEquals("ltd-dispensation", type.id)
        // The row's own fulfillment (copied when it was filed) wins over what the type says now.
        assertEquals(Fulfillment.APPOINTMENT, detail.fulfillment)
        assertEquals(listOf("acara", "jumlah", "tanggal", "periode", "jam"), type.fields.map { it.key })
        assertEquals("Surat undangan", type.uploadRequirements.single().label)
    }

    @Test
    fun `the stored answers decode with the type's field definitions`() {
        assertEquals(
            mapOf(
                "acara" to RequestFieldValue.Text("Olimpiade"),
                "jumlah" to RequestFieldValue.Number(3),
                "tanggal" to RequestFieldValue.Date(LocalDate.of(2026, 11, 21)),
                "periode" to RequestFieldValue.DateRange(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 23)),
                "jam" to RequestFieldValue.Time("09:30"),
            ),
            detail.fieldValues,
        )
    }

    @Test
    fun `an attachment keeps the requirement it answers and an extra has none`() {
        assertEquals("surat", detail.attachments!![0].requirement)
        assertNull(detail.attachments!![1].requirement)
    }

    @Test
    fun `history maps its kind, revision items and appointment`() {
        val history = detail.history!!
        assertEquals(HistoryKind.FILED_ON_BEHALF, history[0].kind)
        assertEquals(listOf(RevisionItem("Surat undangan", "Buram")), history[1].items)
        assertNull(history[1].kind)
        assertEquals(HistoryKind.SCHEDULED, history[2].kind)
        assertEquals("Ijazah asli", history[2].appointment?.bring)
        assertNull(history[2].appointment?.deadline)
    }

    @Test
    fun `a history kind this build does not know is null, not a crash`() {
        assertNull(detail.history!![3].kind)
    }

    @Test
    fun `the list row carries the stage inputs and names the fulfillment through its type definition`() {
        val letters = LetterMapper.toDomainList(
            lettersResponse(
                """{"success":true,"result":[
                    {"id":"l1","status":"PENDING","approvalStatus":"PENDING","letterTypeDefinition":{"id":"t","name":"Ket. Aktif","fulfillment":"LETTER"}},
                    {"id":"l2","status":"PROCESS","appointment":{"date":"2026-11-20","startTime":"08:00","endTime":"09:00","bring":"KTP"},"fulfillment":"APPOINTMENT"},
                    {"id":"l3","status":"APPROVED"}
                ]}"""
            )
        )

        assertEquals(RequestStage.AWAITING_APPROVAL, letters[0].stage)
        assertEquals(Fulfillment.LETTER, letters[0].fulfillment)
        assertEquals(RequestStage.SCHEDULED, letters[1].stage)
        assertEquals(Fulfillment.APPOINTMENT, letters[1].fulfillment)
        // No fulfillment anywhere: the letter is of the older flow and keeps the plain words.
        assertEquals(RequestStage.ACCEPTED, letters[2].stage)
        assertEquals(ApprovalStatus.NOT_REQUIRED, letters[2].approvalStatus)
        assertNull(letters[2].fulfillment)
    }

    @Test
    fun `a letter of the older contract maps with no type, no answers and no validity`() {
        val old = LetterMapper.toDomain(
            letterFlowDetailResponse("""{"success":true,"result":{"id":"old","status":"PENDING","letterType":"DISPENSATION"}}""")
        )!!

        assertNull(old.type)
        assertNull(old.validity)
        assertNull(old.appointment)
        assertNull(old.hours)
        assertTrue(old.fieldValues.isEmpty())
        assertEquals(RequestStage.WAITING, old.stage)
    }

    // ---- create body ----

    @Test
    fun `a create under a type names letterTypeId, the answers and the requirement, and no letterType`() {
        val body = createBody(
            create(
                fieldValues = mapOf(
                    "acara" to RequestFieldValue.Text("Olimpiade"),
                    "periode" to RequestFieldValue.DateRange(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 22)),
                ),
                hours = Hours("13:00", "15:00"),
            )
        )

        assertEquals("ltd-dispensation", body.get("letterTypeId").asString)
        assertFalse(body.has("letterType"))
        assertEquals("Olimpiade", body.getAsJsonObject("fieldValues").get("acara").asString)
        assertEquals("2026-11-22", body.getAsJsonObject("fieldValues").getAsJsonObject("periode").get("end").asString)
        assertEquals("13:00", body.getAsJsonObject("hours").get("startTime").asString)
        assertEquals("15:00", body.getAsJsonObject("hours").get("endTime").asString)
        val attachment = body.getAsJsonArray("attachments")[0].asJsonObject
        assertEquals("surat", attachment.get("requirement").asString)
        assertEquals("PHOTO", attachment.get("type").asString)
    }

    @Test
    fun `a create without answers or hours leaves both keys out`() {
        val body = createBody(create())

        assertFalse(body.has("fieldValues"))
        assertFalse(body.has("hours"))
    }

    @Test
    fun `the older create still sends its letterType and no letterTypeId`() {
        val body = createBody(create(letterType = "DISPENSATION", letterTypeId = null))

        assertEquals("DISPENSATION", body.get("letterType").asString)
        assertFalse(body.has("letterTypeId"))
    }

    @Test
    fun `a blank letterType is left out`() {
        assertFalse(createBody(create(letterType = "")).has("letterType"))
    }

    @Test
    fun `an attachment without a requirement sends no requirement key`() {
        val body = createBody(create(attachments = listOf(LetterAttachment("DOCUMENT", "k2"))))

        assertFalse(body.getAsJsonArray("attachments")[0].asJsonObject.has("requirement"))
    }

    // ---- resubmit body ----

    private fun resubmit(
        fieldValues: Map<String, RequestFieldValue>? = null,
        hours: Hours? = null,
        attachments: List<LetterAttachment> = emptyList(),
        clearHours: Boolean = false,
        recipientIds: List<String> = listOf("u2"),
    ) = LetterActions(
        beginDate = "2026-11-21T00:00:00.000Z",
        reason = "Olimpiade",
        recipientIds = recipientIds,
        attachments = attachments,
        endDate = "2026-11-22T00:00:00.000Z",
        subject = "Dispensasi",
        isPrinted = false,
        letterType = "DISPENSATION",
        actions = "RESUBMIT",
        fieldValues = fieldValues,
        hours = hours,
        clearHours = clearHours,
    )

    @Test
    fun `a resubmit with answers replaces them whole and keeps the RESUBMIT action`() {
        val body = resubmitBody(
            resubmit(
                fieldValues = mapOf("jam" to RequestFieldValue.Time("09:30"), "jumlah" to RequestFieldValue.Number(2)),
                hours = Hours("08:00", "10:00"),
                attachments = listOf(LetterAttachment("PHOTO", "k1", "surat")),
            )
        )

        assertEquals("RESUBMIT", body.get("action").asString)
        assertEquals("09:30", body.getAsJsonObject("fieldValues").get("jam").asString)
        assertEquals(2L, body.getAsJsonObject("fieldValues").get("jumlah").asLong)
        assertEquals("08:00", body.getAsJsonObject("hours").get("startTime").asString)
        assertEquals("surat", body.getAsJsonArray("attachments")[0].asJsonObject.get("requirement").asString)
    }

    @Test
    fun `a resubmit without answers or hours omits them so the server keeps the stored ones`() {
        val body = resubmitBody(resubmit())

        assertFalse(body.has("fieldValues"))
        assertFalse(body.has("hours"))
        assertFalse(body.has("attachments"))
    }

    @Test
    fun `a resubmit that clears the hours sends an explicit null, one that sets them sends the object`() {
        val cleared = resubmitBody(resubmit(clearHours = true))
        assertTrue(cleared.has("hours"))
        assertTrue(cleared.get("hours").isJsonNull)

        val set = resubmitBody(resubmit(hours = Hours("08:00", "10:00")))
        assertEquals("08:00", set.getAsJsonObject("hours").get("startTime").asString)

        // Gson of the app: the wire text, not just the tree.
        val text = gson.toJson(LetterMapper.toRequest(resubmit(clearHours = true)))
        assertTrue(text, text.contains("\"hours\":null"))
    }

    @Test
    fun `a resubmit that names nobody omits recipientIds, since the server wants at least one when present`() {
        assertFalse(resubmitBody(resubmit(recipientIds = emptyList())).has("recipientIds"))
        assertEquals(1, resubmitBody(resubmit(recipientIds = listOf("u-1"))).getAsJsonArray("recipientIds").size())
    }

    @Test
    fun `a create that names nobody omits recipientIds`() {
        assertFalse(createBody(create(recipientIds = emptyList())).has("recipientIds"))
    }

    @Test
    fun `a resubmit with an empty answer map still sends it, which clears the stored answers`() {
        val body = resubmitBody(resubmit(fieldValues = emptyMap()))

        assertTrue(body.has("fieldValues"))
        assertEquals(0, body.getAsJsonObject("fieldValues").size())
    }
}
