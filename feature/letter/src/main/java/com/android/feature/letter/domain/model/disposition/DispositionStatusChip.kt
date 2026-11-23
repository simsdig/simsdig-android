package com.android.feature.letter.domain.model.disposition

enum class ChipTone { INFO, WARNING, SUCCESS, ERROR, NEUTRAL }

data class DispositionStatusChip(val label: String, val tone: ChipTone) {

    companion object {

        /**
         * One derivation for the list row and the detail. A list row carries neither events nor the
         * reply letter, so it passes the defaults and reads "Didisposisi" / "Menunggu surat balasan".
         */
        fun of(
            status: DispositionStatus,
            result: DispositionResult?,
            deadlineState: DeadlineState,
            replyLetterStatus: OutgoingLetterStatus? = null,
            forwarded: Boolean = false,
        ): DispositionStatusChip = when (status) {
            DispositionStatus.OPEN -> when {
                deadlineState == DeadlineState.OVERDUE ->
                    DispositionStatusChip(DeadlineState.OVERDUE.label, ChipTone.ERROR)
                forwarded -> DispositionStatusChip("Diteruskan", ChipTone.INFO)
                else -> DispositionStatusChip(DispositionStatus.OPEN.label, ChipTone.INFO)
            }

            DispositionStatus.AWAITING_REPLY ->
                DispositionStatusChip(replyLabel(replyLetterStatus), ChipTone.WARNING)

            DispositionStatus.AWAITING_MEETING,
            DispositionStatus.AWAITING_VALIDATION,
            DispositionStatus.AWAITING_DATA -> DispositionStatusChip(status.label, ChipTone.WARNING)

            DispositionStatus.CLOSED -> DispositionStatusChip(
                label = result?.let { "${status.label} · ${it.label}" } ?: status.label,
                tone = ChipTone.SUCCESS,
            )

            DispositionStatus.UNKNOWN -> DispositionStatusChip(status.label, ChipTone.NEUTRAL)
        }

        fun of(item: DispositionListItem): DispositionStatusChip =
            of(item.status, item.result, item.deadlineState)

        fun of(disposition: Disposition): DispositionStatusChip = of(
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
    }
}
