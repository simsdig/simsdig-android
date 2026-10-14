package com.android.feature.lms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Error500
import com.android.core.designsystem.theme.Info500
import com.android.core.designsystem.theme.Secondary500
import com.android.core.designsystem.theme.Success500
import com.android.core.designsystem.theme.Warning700
import com.android.feature.lms.domain.model.SubmissionStatus

/**
 * Semantic status colors for the LMS feature, sourced from the shared design system so there is a
 * single source of truth (no duplicated hex). [Warning700] is the readable amber used for chip text.
 */
internal object LmsColors {
    val Success = Success500
    val Warning = Warning700
    val Info = Info500
    val Muted = Secondary500
    val Danger = Error500
}

internal data class StatusVisual(val label: String, val color: Color)

internal fun SubmissionStatus.visual(): StatusVisual = when (this) {
    SubmissionStatus.NOT_SUBMITTED -> StatusVisual("Belum dikumpulkan", LmsColors.Warning)
    SubmissionStatus.DRAFT -> StatusVisual("Draf", LmsColors.Muted)
    SubmissionStatus.SUBMITTED -> StatusVisual("Dikumpulkan", LmsColors.Info)
    // Accepted, but after the deadline (the assignment allowed late turn-ins).
    SubmissionStatus.LATE -> StatusVisual("Terlambat", LmsColors.Warning)
    SubmissionStatus.GRADED -> StatusVisual("Dinilai", LmsColors.Success)
    SubmissionStatus.RETURNED -> StatusVisual("Dikembalikan", LmsColors.Success)
}

@Composable
fun SubmissionStatusChip(
    status: SubmissionStatus,
    modifier: Modifier = Modifier,
) {
    val visual = status.visual()
    Text(
        text = visual.label,
        style = MaterialTheme.typography.labelSmall,
        color = visual.color,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(visual.color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
