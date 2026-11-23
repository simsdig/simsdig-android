package com.android.feature.letter.domain.model.request

import org.junit.Assert.assertEquals
import org.junit.Test

/** The web's `letterStageConfig` table, row by row. */
class RequestStageTest {

    private fun stage(
        status: String?,
        approval: ApprovalStatus = ApprovalStatus.NOT_REQUIRED,
        appointment: Boolean = false,
        fulfillment: Fulfillment? = Fulfillment.LETTER,
    ) = requestStageOf(status, approval, appointment, fulfillment)

    @Test
    fun `a letter of the older flow keeps the plain status words`() {
        listOf<Fulfillment?>(Fulfillment.REVIEW, null).forEach { fulfillment ->
            val read = { status: String, approval: ApprovalStatus -> stage(status, approval, false, fulfillment).label }
            assertEquals("Menunggu", read("PENDING", ApprovalStatus.NOT_REQUIRED))
            assertEquals("Menunggu", read("PENDING", ApprovalStatus.PENDING))
            assertEquals("Diproses", read("PROCESS", ApprovalStatus.NOT_REQUIRED))
            assertEquals("Revisi", read("REVISION", ApprovalStatus.NOT_REQUIRED))
            assertEquals("Disetujui", read("APPROVED", ApprovalStatus.NOT_REQUIRED))
            assertEquals("Ditolak", read("REJECTED", ApprovalStatus.NOT_REQUIRED))
            assertEquals("Dibatalkan", read("CANCELLED", ApprovalStatus.NOT_REQUIRED))
        }
    }

    @Test
    fun `a pending request reads by its approval`() {
        assertEquals(RequestStage.AWAITING_APPROVAL, stage("PENDING", ApprovalStatus.PENDING))
        assertEquals(RequestStage.APPROVED_AWAITING_TU, stage("PENDING", ApprovalStatus.APPROVED))
        assertEquals(RequestStage.SUBMITTED, stage("PENDING", ApprovalStatus.NOT_REQUIRED))
        assertEquals(RequestStage.SUBMITTED, stage("PENDING", ApprovalStatus.REJECTED))
    }

    @Test
    fun `a request in process reads by whether it has an appointment`() {
        assertEquals(RequestStage.SCHEDULED, stage("PROCESS", appointment = true))
        assertEquals(RequestStage.PROCESSING, stage("PROCESS", appointment = false))
        assertEquals(RequestStage.PROCESSING, stage("PROCESS", ApprovalStatus.APPROVED))
    }

    @Test
    fun `the closing statuses map one to one`() {
        assertEquals(RequestStage.RETURNED, stage("REVISION"))
        assertEquals(RequestStage.DONE, stage("APPROVED"))
        assertEquals(RequestStage.REJECTED, stage("REJECTED"))
        assertEquals(RequestStage.CANCELLED, stage("CANCELLED"))
    }

    @Test
    fun `an approval status does not change a status past PENDING`() {
        assertEquals(RequestStage.DONE, stage("APPROVED", ApprovalStatus.PENDING))
        assertEquals(RequestStage.RETURNED, stage("REVISION", ApprovalStatus.APPROVED))
    }

    @Test
    fun `an unknown or missing status reads as submitted`() {
        assertEquals(RequestStage.SUBMITTED, stage("SOMETHING_NEW"))
        assertEquals(RequestStage.SUBMITTED, stage(null))
    }

    @Test
    fun `the status is read case-insensitively`() {
        assertEquals(RequestStage.DONE, stage("approved"))
    }

    @Test
    fun `the labels are the Indonesian wording of the web`() {
        assertEquals(
            listOf(
                "Diajukan", "Menunggu persetujuan", "Disetujui, menunggu TU", "Diproses TU", "Dijadwalkan",
                "Dikembalikan", "Selesai", "Ditolak", "Dibatalkan",
            ),
            RequestStage.entries.map { it.label }.drop(4),
        )
    }

    @Test
    fun `an approval value the server adds reads as not required`() {
        assertEquals(ApprovalStatus.NOT_REQUIRED, ApprovalStatus.from("SOMETHING_NEW"))
        assertEquals(ApprovalStatus.NOT_REQUIRED, ApprovalStatus.from(null))
        assertEquals(ApprovalStatus.REJECTED, ApprovalStatus.from("REJECTED"))
    }
}
