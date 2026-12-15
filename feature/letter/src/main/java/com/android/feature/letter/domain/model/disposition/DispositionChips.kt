package com.android.feature.letter.domain.model.disposition

import com.android.feature.letter.domain.model.ChipTone
import com.android.feature.letter.domain.model.StatusChip

/**
 * One derivation for the list row and the detail. A list row carries neither events nor the
 * reply letter, so it passes the defaults and reads "Didisposisi" / "Menunggu surat balasan".
 */
fun dispositionChip(
    status: DispositionStatus,
    result: DispositionResult?,
    deadlineState: DeadlineState,
    replyLetterStatus: OutgoingLetterStatus? = null,
    forwarded: Boolean = false,
): StatusChip = when (status) {
    DispositionStatus.OPEN -> when {
        deadlineState == DeadlineState.OVERDUE ->
            StatusChip(DeadlineState.OVERDUE.label, ChipTone.ERROR)
        forwarded -> StatusChip("Diteruskan", ChipTone.INFO)
        else -> StatusChip(DispositionStatus.OPEN.label, ChipTone.INFO)
    }

    DispositionStatus.AWAITING_REPLY ->
        StatusChip(replyLabel(replyLetterStatus), ChipTone.WARNING)

    DispositionStatus.AWAITING_MEETING,
    DispositionStatus.AWAITING_VALIDATION,
    DispositionStatus.AWAITING_DATA -> StatusChip(status.label, ChipTone.WARNING)

    DispositionStatus.CLOSED -> StatusChip(
        label = result?.let { "${status.label} · ${it.label}" } ?: status.label,
        tone = ChipTone.SUCCESS,
    )

    DispositionStatus.UNKNOWN -> StatusChip(status.label, ChipTone.NEUTRAL)
}

fun dispositionChip(item: DispositionListItem): StatusChip =
    dispositionChip(item.status, item.result, item.deadlineState)

fun dispositionChip(disposition: Disposition): StatusChip = dispositionChip(
    status = disposition.status,
    result = disposition.result,
    deadlineState = disposition.deadlineState,
    replyLetterStatus = disposition.replyLetter?.status,
    forwarded = disposition.wasForwarded,
)

// A returned letter is back with its drafter, so it reads the same as no letter yet.
private fun replyLabel(status: OutgoingLetterStatus?): String = when (status) {
    OutgoingLetterStatus.AWAITING_REVIEW -> "Menunggu pemeriksaan"
    OutgoingLetterStatus.AWAITING_APPROVAL -> "Menunggu persetujuan"
    OutgoingLetterStatus.APPROVED,
    OutgoingLetterStatus.AWAITING_SIGNATURE -> "Menunggu tanda tangan"
    else -> DispositionStatus.AWAITING_REPLY.label
}
