package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.HistoryKind
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.domain.model.request.RequestCategory
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.model.request.ValidityRule
import com.android.feature.letter.domain.model.request.RevisionItem
import com.android.feature.letter.domain.model.request.UploadRequirement
import com.android.feature.letter.history
import com.android.feature.letter.letterDetail
import com.android.feature.letter.ui.outgoing.components.StepState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LetterDetailModelsTest {

    private fun steps(
        stage: RequestStage,
        approval: ApprovalStatus = ApprovalStatus.NOT_REQUIRED,
        fulfillment: Fulfillment? = Fulfillment.LETTER,
        appointment: Boolean = false,
    ) = requestSteps(stage, approval, fulfillment, appointment)

    private fun List<RequestStep>.labels() = map { it.label }
    private fun List<RequestStep>.states() = map { it.state }

    @Test
    fun `a letter of the older flow runs Menunggu, Diproses, Disetujui`() {
        val processing = steps(RequestStage.IN_REVIEW, fulfillment = Fulfillment.REVIEW)
        assertEquals(listOf("Menunggu", "Diproses", "Disetujui"), processing.labels())
        assertEquals(listOf(StepState.DONE, StepState.CURRENT, StepState.UPCOMING), processing.states())

        assertEquals(StepState.CURRENT, steps(RequestStage.WAITING, fulfillment = null).states().first())
        assertEquals(List(3) { StepState.DONE }, steps(RequestStage.ACCEPTED, fulfillment = Fulfillment.REVIEW).states())
        assertEquals(
            listOf("Menunggu", "Revisi", "Disetujui"),
            steps(RequestStage.REVISION, fulfillment = Fulfillment.REVIEW).labels(),
        )
    }

    @Test
    fun `an izin runs Diajukan, Persetujuan, Selesai`() {
        val waiting = steps(RequestStage.AWAITING_APPROVAL, ApprovalStatus.PENDING, Fulfillment.APPROVAL)
        assertEquals(listOf("Diajukan", "Persetujuan", "Selesai"), waiting.labels())
        assertEquals(listOf(StepState.DONE, StepState.CURRENT, StepState.UPCOMING), waiting.states())
        assertEquals(
            List(3) { StepState.DONE },
            steps(RequestStage.DONE, ApprovalStatus.APPROVED, Fulfillment.APPROVAL).states(),
        )
        val rejected = steps(RequestStage.REJECTED, ApprovalStatus.REJECTED, Fulfillment.APPROVAL)
        assertEquals(listOf("Diajukan", "Ditolak", "Selesai"), rejected.labels())
    }

    @Test
    fun `a request without approval runs Diajukan, Diproses TU, Selesai`() {
        val steps = steps(RequestStage.PROCESSING)

        assertEquals(listOf("Diajukan", "Diproses TU", "Selesai"), steps.labels())
        assertEquals(listOf(StepState.DONE, StepState.CURRENT, StepState.UPCOMING), steps.states())
    }

    @Test
    fun `a request that needs approval has the Persetujuan step`() {
        val waiting = steps(RequestStage.AWAITING_APPROVAL, ApprovalStatus.PENDING)

        assertEquals(listOf("Diajukan", "Persetujuan", "Diproses TU", "Selesai"), waiting.labels())
        assertEquals(
            listOf(StepState.DONE, StepState.CURRENT, StepState.UPCOMING, StepState.UPCOMING),
            waiting.states(),
        )

        val approved = steps(RequestStage.APPROVED_AWAITING_TU, ApprovalStatus.APPROVED)
        assertEquals(
            listOf(StepState.DONE, StepState.DONE, StepState.CURRENT, StepState.UPCOMING),
            approved.states(),
        )
    }

    @Test
    fun `an appointment service runs Diajukan, Dijadwalkan, Selesai`() {
        val waiting = steps(RequestStage.PROCESSING, fulfillment = Fulfillment.APPOINTMENT)
        assertEquals(listOf("Diajukan", "Dijadwalkan", "Selesai"), waiting.labels())
        assertEquals(listOf(StepState.DONE, StepState.CURRENT, StepState.UPCOMING), waiting.states())

        // A booked visit alone is enough, even when the type did not travel with the letter.
        val booked = steps(RequestStage.SCHEDULED, appointment = true)
        assertEquals(listOf("Diajukan", "Dijadwalkan", "Selesai"), booked.labels())
    }

    @Test
    fun `a finished request has every step done`() {
        assertEquals(List(4) { StepState.DONE }, steps(RequestStage.DONE, ApprovalStatus.APPROVED).states())
    }

    @Test
    fun `a rejection by the approver stops at Persetujuan and takes the name Ditolak`() {
        val steps = steps(RequestStage.REJECTED, ApprovalStatus.REJECTED)

        assertEquals(listOf("Diajukan", "Ditolak", "Diproses TU", "Selesai"), steps.labels())
        assertEquals(StepState.REJECTED, steps[1].state)
    }

    @Test
    fun `a rejection by TU stops at Diproses TU`() {
        val steps = steps(RequestStage.REJECTED, ApprovalStatus.APPROVED)

        assertEquals(listOf("Diajukan", "Persetujuan", "Ditolak", "Selesai"), steps.labels())
        assertEquals(listOf(StepState.DONE, StepState.DONE, StepState.REJECTED, StepState.UPCOMING), steps.states())
    }

    @Test
    fun `a cancelled request marks the step it was waiting at`() {
        val atApproval = steps(RequestStage.CANCELLED, ApprovalStatus.PENDING)
        assertEquals("Dibatalkan", atApproval[1].label)

        val atTu = steps(RequestStage.CANCELLED)
        assertEquals(listOf("Diajukan", "Dibatalkan", "Selesai"), atTu.labels())
        assertEquals(StepState.REJECTED, atTu[1].state)
    }

    @Test
    fun `a returned request is marked Dikembalikan at the TU step`() {
        val steps = steps(RequestStage.RETURNED)

        assertEquals(listOf("Diajukan", "Dikembalikan", "Selesai"), steps.labels())
        assertEquals(StepState.RETURNED, steps[1].state)
    }

    // ---- the returned card ----

    private val revisionEntry = History(
        status = "REVISION",
        note = "Dokumen buram",
        items = listOf(RevisionItem("Surat undangan", "Foto terlalu gelap"), RevisionItem("Nama acara", "Kurang lengkap")),
    )

    @Test
    fun `a returned request carries the latest return note and its items`() {
        val older = History(status = "REVISION", note = "Catatan lama", items = listOf(RevisionItem("Lama", "x")))
        val detail = letterDetail(status = "REVISION", history = listOf(history(), older, history(status = "PENDING"), revisionEntry))

        val notice = detail.returnedNotice!!

        assertEquals("Dokumen buram", notice.note)
        assertEquals(listOf("Surat undangan", "Nama acara"), notice.items.map { it.item })
    }

    @Test
    fun `a request that is not returned has no returned card`() {
        assertNull(letterDetail(status = "PROCESS", history = listOf(revisionEntry)).returnedNotice)
    }

    @Test
    fun `a returned request whose history carries no note still gets its card`() {
        val notice = letterDetail(status = "REVISION", history = emptyList()).returnedNotice!!

        assertNull(notice.note)
        assertEquals(emptyList<RevisionItem>(), notice.items)
    }

    @Test
    fun `the ui state offers the steps and the notice of its letter`() {
        val state = LetterDetailUiState(letter = letterDetail(status = "REVISION", history = listOf(revisionEntry)))

        assertEquals(StepState.RETURNED, state.steps[1].state)
        assertEquals("Dokumen buram", state.returnedNotice?.note)
        assertEquals(emptyList<RequestStep>(), LetterDetailUiState().steps)
    }

    // ---- attachments ----

    private val type = RequestType(
        id = "t", name = "Surat Dispensasi", category = RequestCategory.STUDENT, description = null, legacyType = null,
        fastLane = false, fulfillment = Fulfillment.APPROVAL, validityRule = ValidityRule.NONE, fields = emptyList(),
        uploadRequirements = listOf(UploadRequirement(key = "surat", label = "Surat undangan")),
    )

    @Test
    fun `an attachment is named by its requirement and falls back to Lampiran`() {
        val detail = letterDetail(type = type)

        assertEquals("Surat undangan", detail.attachmentLabel(LetterAttachment("PHOTO", "a.jpg", "surat")))
        assertEquals("Lampiran", detail.attachmentLabel(LetterAttachment("PHOTO", "b.jpg", "tidak-dikenal")))
        assertEquals("Lampiran", detail.attachmentLabel(LetterAttachment("PHOTO", "c.jpg")))
        assertEquals("Lampiran", letterDetail().attachmentLabel(LetterAttachment("PHOTO", "d.jpg", "surat")))
    }

    // ---- history ----

    @Test
    fun `every history kind has its own words and no kind has none`() {
        val expected = mapOf(
            HistoryKind.FILED_ON_BEHALF to "Diinput TU atas permintaan langsung",
            HistoryKind.APPROVAL_APPROVED to "Disetujui penyetuju",
            HistoryKind.APPROVAL_REJECTED to "Ditolak penyetuju",
            HistoryKind.SCHEDULED to "Dijadwalkan datang ke TU",
            HistoryKind.COMPLETED to "Selesai",
            HistoryKind.NO_SHOW to "Ditutup karena tidak datang",
            HistoryKind.LETTER_ISSUED to "Surat terbit",
            HistoryKind.LETTER_REJECTED to "Surat ditolak kepala sekolah",
            HistoryKind.SENT_BACK_FOR_APPROVAL to "Diubah pemohon, menunggu persetujuan ulang",
            HistoryKind.LETTER_INVALIDATED to "Surat dinyatakan tidak berlaku",
        )

        assertEquals(HistoryKind.entries.toSet(), expected.keys)
        expected.forEach { (kind, label) -> assertEquals(label, historyLabel(History(kind = kind))) }
        assertNull(historyLabel(History(status = "PROCESS")))
    }

    // ---- validity and appointment ride on the detail ----

    @Test
    fun `the detail keeps its validity and appointment for the cards`() {
        val appointment = Appointment("2026-11-20", "08:00", "11:00", "Ijazah asli", deadline = "2026-11-27")
        val detail = letterDetail(status = "PROCESS", appointment = appointment, validity = LetterValidity.INVALID)

        assertEquals(RequestStage.SCHEDULED, detail.stage)
        assertEquals(LetterValidity.INVALID, detail.validity)
        assertEquals("Jumat, 20 November 2026", formatAppointmentDate(detail.appointment?.date))
        assertEquals("Jumat, 27 November 2026", formatAppointmentDate(detail.appointment?.deadline))
    }
}
