package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.HistoryKind
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.domain.model.request.isRequestFlow
import com.android.feature.letter.domain.model.request.RevisionItem
import com.android.feature.letter.ui.outgoing.components.StepState

const val DEFAULT_ATTACHMENT_LABEL = "Lampiran"
const val INVALID_LETTER_NOTE = "Surat ini tidak berlaku lagi karena status murid sudah berubah."

data class RequestStep(val label: String, val state: StepState)

/** What TU wrote when it sent the request back: the general note and the note per item. */
data class ReturnedNotice(val note: String?, val items: List<RevisionItem>)

/**
 * Where a request stands, as the stepper draws it. A request that needs no approval skips that step,
 * an appointment service runs Diajukan, Dijadwalkan, Selesai and an izin ends with its approval:
 * Diajukan, Persetujuan, Selesai. A letter of the older (REVIEW) flow reads Menunggu, Diproses,
 * Disetujui. A stop (returned, rejected, cancelled) marks the step it stopped at and takes that name.
 */
fun requestSteps(
    stage: RequestStage,
    approvalStatus: ApprovalStatus,
    fulfillment: Fulfillment?,
    hasAppointment: Boolean,
): List<RequestStep> {
    val reviewFlow = !fulfillment.isRequestFlow()
    val appointmentFlow = !reviewFlow && (fulfillment == Fulfillment.APPOINTMENT || hasAppointment)
    val approvalOnly = fulfillment == Fulfillment.APPROVAL
    val needsApproval = approvalStatus != ApprovalStatus.NOT_REQUIRED
    val labels = when {
        reviewFlow -> listOf("Menunggu", "Diproses", "Disetujui")
        appointmentFlow -> listOf("Diajukan", "Dijadwalkan", "Selesai")
        approvalOnly -> listOf("Diajukan", "Persetujuan", "Selesai")
        needsApproval -> listOf("Diajukan", "Persetujuan", "Diproses TU", "Selesai")
        else -> listOf("Diajukan", "Diproses TU", "Selesai")
    }
    // Index of the step the request waits at; the one before it are done.
    val approvalIndex = if (approvalOnly) 1 else if (appointmentFlow || reviewFlow || !needsApproval) 0 else 1
    val workIndex = when {
        reviewFlow || appointmentFlow || approvalOnly -> 1
        needsApproval -> 2
        else -> 1
    }

    fun at(index: Int, stopped: StepState, name: String? = null) = labels.mapIndexed { i, label ->
        RequestStep(
            label = if (i == index && name != null) name else label,
            state = when {
                i < index -> StepState.DONE
                i == index -> stopped
                else -> StepState.UPCOMING
            },
        )
    }

    return when (stage) {
        RequestStage.SUBMITTED -> at(if (approvalOnly) approvalIndex else workIndex, StepState.CURRENT)
        RequestStage.WAITING -> at(0, StepState.CURRENT)
        RequestStage.IN_REVIEW -> at(workIndex, StepState.CURRENT)
        RequestStage.ACCEPTED -> labels.map { RequestStep(it, StepState.DONE) }
        RequestStage.REVISION -> at(workIndex, StepState.RETURNED, RequestStage.REVISION.label)
        RequestStage.AWAITING_APPROVAL -> at(approvalIndex, StepState.CURRENT)
        RequestStage.APPROVED_AWAITING_TU, RequestStage.PROCESSING, RequestStage.SCHEDULED ->
            at(workIndex, StepState.CURRENT)
        RequestStage.DONE -> labels.map { RequestStep(it, StepState.DONE) }
        RequestStage.RETURNED -> at(workIndex, StepState.RETURNED, RequestStage.RETURNED.label)
        RequestStage.REJECTED -> {
            val rejectedByApprover = approvalStatus == ApprovalStatus.REJECTED
            at(if (rejectedByApprover) approvalIndex else workIndex, StepState.REJECTED, RequestStage.REJECTED.label)
        }
        RequestStage.CANCELLED -> {
            val waitingForApproval = approvalStatus == ApprovalStatus.PENDING && !appointmentFlow
            at(if (waitingForApproval) approvalIndex else workIndex, StepState.REJECTED, RequestStage.CANCELLED.label)
        }
    }
}

/** The last entry that sent the request back; the history is read oldest first. */
val LetterDetail.returnedNotice: ReturnedNotice?
    get() {
        if (stage != RequestStage.RETURNED && stage != RequestStage.REVISION) return null
        val entry = history.orEmpty().lastOrNull { it.status.equals("REVISION", ignoreCase = true) }
        return ReturnedNotice(note = entry?.note?.takeIf { it.isNotBlank() }, items = entry?.items.orEmpty())
    }

/** The upload requirement's label, so "Surat undangan" is shown instead of the file's key. */
fun LetterDetail.attachmentLabel(attachment: LetterAttachment): String {
    val key = attachment.requirement ?: return DEFAULT_ATTACHMENT_LABEL
    return type?.uploadRequirements?.firstOrNull { it.key == key }?.label?.takeIf { it.isNotBlank() }
        ?: DEFAULT_ATTACHMENT_LABEL
}

/** The words for a history entry: its kind when it has one this build knows, else the status label. */
fun historyLabel(entry: History): String? = when (entry.kind) {
    HistoryKind.FILED_ON_BEHALF -> "Diinput TU atas permintaan langsung"
    HistoryKind.APPROVAL_APPROVED -> "Disetujui penyetuju"
    HistoryKind.APPROVAL_REJECTED -> "Ditolak penyetuju"
    HistoryKind.SCHEDULED -> "Dijadwalkan datang ke TU"
    HistoryKind.COMPLETED -> "Selesai"
    HistoryKind.NO_SHOW -> "Ditutup karena tidak datang"
    HistoryKind.LETTER_ISSUED -> "Surat terbit"
    HistoryKind.LETTER_REJECTED -> "Surat ditolak kepala sekolah"
    HistoryKind.SENT_BACK_FOR_APPROVAL -> "Diubah pemohon, menunggu persetujuan ulang"
    HistoryKind.LETTER_INVALIDATED -> "Surat dinyatakan tidak berlaku"
    null -> null
}

/** The note under an entry; one that only repeats the kind's own words (a filing on behalf stores them) is left out. */
fun historyNoteOf(entry: History): String? {
    val note = entry.note?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return if (entry.kind != null && note == historyLabel(entry)) null else note
}
