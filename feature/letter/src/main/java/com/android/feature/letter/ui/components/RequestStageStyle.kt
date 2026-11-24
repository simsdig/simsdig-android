package com.android.feature.letter.ui.components

import com.android.feature.letter.R
import com.android.feature.letter.domain.model.disposition.ChipTone
import com.android.feature.letter.domain.model.request.RequestStage

/** How loud a stage reads: waiting is quiet, TU working and a return call for attention, the ends are green or red. */
fun RequestStage.tone(): ChipTone = when (this) {
    RequestStage.SUBMITTED, RequestStage.AWAITING_APPROVAL, RequestStage.WAITING -> ChipTone.NEUTRAL
    RequestStage.APPROVED_AWAITING_TU, RequestStage.PROCESSING, RequestStage.RETURNED,
    RequestStage.IN_REVIEW, RequestStage.REVISION -> ChipTone.WARNING
    RequestStage.SCHEDULED -> ChipTone.INFO
    RequestStage.DONE, RequestStage.ACCEPTED -> ChipTone.SUCCESS
    RequestStage.REJECTED -> ChipTone.ERROR
    RequestStage.CANCELLED -> ChipTone.NEUTRAL
}

fun RequestStage.iconRes(): Int = when (this) {
    RequestStage.SUBMITTED, RequestStage.AWAITING_APPROVAL, RequestStage.WAITING -> R.drawable.ic_pending_24
    RequestStage.APPROVED_AWAITING_TU, RequestStage.PROCESSING, RequestStage.IN_REVIEW -> R.drawable.ic_process_24
    RequestStage.SCHEDULED -> R.drawable.ic_calendar_24
    RequestStage.RETURNED, RequestStage.REVISION -> R.drawable.ic_revision_24
    RequestStage.DONE, RequestStage.ACCEPTED -> R.drawable.ic_check_circle_24
    RequestStage.REJECTED, RequestStage.CANCELLED -> R.drawable.ic_cancel_24
}
