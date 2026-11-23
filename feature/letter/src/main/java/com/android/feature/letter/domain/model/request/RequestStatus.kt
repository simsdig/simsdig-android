package com.android.feature.letter.domain.model.request

/** The approval a request passes before TU sees it. */
enum class ApprovalStatus {
    NOT_REQUIRED, PENDING, APPROVED, REJECTED;

    companion object {
        /** Absent or unknown reads as NOT_REQUIRED, which is what every letter filed before SG-491 carries. */
        fun from(raw: String?): ApprovalStatus = entries.firstOrNull { it.name == raw } ?: NOT_REQUIRED
    }
}

/** Whether an issued letter still holds; null on the letter means the type has no validity rule. */
enum class LetterValidity {
    VALID, INVALID;

    companion object {
        fun from(raw: String?): LetterValidity? = entries.firstOrNull { it.name == raw }
    }
}

/** The visit an appointment service ends in; date and times are on the school's clock (WITA). */
data class Appointment(
    /** `YYYY-MM-DD`. */
    val date: String,
    /** `HH:mm`. */
    val startTime: String,
    val endTime: String,
    val bring: String,
    /** `YYYY-MM-DD`, the last day the applicant may come. */
    val deadline: String? = null,
)

/** What a history entry records besides its status. */
enum class HistoryKind {
    FILED_ON_BEHALF,
    APPROVAL_APPROVED,
    APPROVAL_REJECTED,
    SCHEDULED,
    COMPLETED,
    NO_SHOW,
    LETTER_ISSUED,
    LETTER_REJECTED,
    SENT_BACK_FOR_APPROVAL,
    LETTER_INVALIDATED;

    companion object {
        fun from(raw: String?): HistoryKind? = entries.firstOrNull { it.name == raw }
    }
}

/** The note TU left on one item (a field or a document) of a returned request. */
data class RevisionItem(
    val item: String,
    val note: String,
)

/** The label a request shows, derived from the server's status, approval and appointment. */
enum class RequestStage(val label: String) {
    // A letter of the REVIEW flow (older contract) keeps the plain status words it always had.
    WAITING("Menunggu"),
    IN_REVIEW("Diproses"),
    REVISION("Revisi"),
    ACCEPTED("Disetujui"),

    SUBMITTED("Diajukan"),
    AWAITING_APPROVAL("Menunggu persetujuan"),
    APPROVED_AWAITING_TU("Disetujui, menunggu TU"),
    PROCESSING("Diproses TU"),
    SCHEDULED("Dijadwalkan"),
    RETURNED("Dikembalikan"),
    DONE("Selesai"),
    REJECTED("Ditolak"),
    CANCELLED("Dibatalkan"),
}

/** A request filed under a type that ends in a letter, a visit, an approval or a service; REVIEW and absent are the older flow. */
fun Fulfillment?.isRequestFlow(): Boolean = this != null && this != Fulfillment.REVIEW

/**
 * The web's `letterStageConfig`, kept in one place; an unknown status reads as SUBMITTED. A letter that is
 * not a request ([fulfillment] REVIEW or absent) keeps the plain status words, so Revisi is not Dikembalikan.
 */
fun requestStageOf(
    status: String?,
    approvalStatus: ApprovalStatus,
    hasAppointment: Boolean,
    fulfillment: Fulfillment? = null,
): RequestStage = if (!fulfillment.isRequestFlow()) legacyStageOf(status) else when (status?.uppercase()) {
    "PENDING" -> when (approvalStatus) {
        ApprovalStatus.PENDING -> RequestStage.AWAITING_APPROVAL
        ApprovalStatus.APPROVED -> RequestStage.APPROVED_AWAITING_TU
        else -> RequestStage.SUBMITTED
    }
    "PROCESS" -> if (hasAppointment) RequestStage.SCHEDULED else RequestStage.PROCESSING
    "REVISION" -> RequestStage.RETURNED
    "APPROVED" -> RequestStage.DONE
    "REJECTED" -> RequestStage.REJECTED
    "CANCELLED" -> RequestStage.CANCELLED
    else -> RequestStage.SUBMITTED
}

private fun legacyStageOf(status: String?): RequestStage = when (status?.uppercase()) {
    "PENDING" -> RequestStage.WAITING
    "PROCESS" -> RequestStage.IN_REVIEW
    "REVISION" -> RequestStage.REVISION
    "APPROVED" -> RequestStage.ACCEPTED
    "REJECTED" -> RequestStage.REJECTED
    "CANCELLED" -> RequestStage.CANCELLED
    else -> RequestStage.WAITING
}
