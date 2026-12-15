package com.android.feature.letter.ui.outgoing.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.ui.components.StepProgress
import com.android.feature.letter.ui.components.StepState

private val APPROVAL_STEPS = listOf("Diajukan", "Diperiksa", "Disetujui", "TTD", "Selesai")

/**
 * Where a draft stands in the five-step flow, derived from its status alone. A returned or rejected
 * draft marks the step where it stopped; a cancelled or unknown one has no position, so the list is empty.
 */
fun approvalStepStates(status: OutgoingLetterStatus): List<StepState> {
    fun at(index: Int, stopped: StepState): List<StepState> = List(APPROVAL_STEPS.size) { i ->
        when {
            i < index -> StepState.DONE
            i == index -> stopped
            else -> StepState.UPCOMING
        }
    }
    return when (status) {
        OutgoingLetterStatus.DRAFT -> at(0, StepState.CURRENT)
        OutgoingLetterStatus.AWAITING_REVIEW -> at(1, StepState.CURRENT)
        OutgoingLetterStatus.RETURNED_BY_COORDINATOR -> at(1, StepState.RETURNED)
        OutgoingLetterStatus.AWAITING_APPROVAL -> at(2, StepState.CURRENT)
        OutgoingLetterStatus.RETURNED_BY_PRINCIPAL -> at(2, StepState.RETURNED)
        OutgoingLetterStatus.REJECTED -> at(2, StepState.REJECTED)
        OutgoingLetterStatus.APPROVED, OutgoingLetterStatus.AWAITING_SIGNATURE -> at(3, StepState.CURRENT)
        OutgoingLetterStatus.COMPLETED -> List(APPROVAL_STEPS.size) { StepState.DONE }
        OutgoingLetterStatus.CANCELLED, OutgoingLetterStatus.UNKNOWN -> emptyList()
    }
}

@Composable
fun ApprovalProgress(status: OutgoingLetterStatus, modifier: Modifier = Modifier) {
    StepProgress(APPROVAL_STEPS, approvalStepStates(status), modifier)
}
