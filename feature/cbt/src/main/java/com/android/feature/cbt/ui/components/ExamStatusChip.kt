package com.android.feature.cbt.ui.components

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
import com.android.core.designsystem.theme.Info500
import com.android.core.designsystem.theme.Secondary500
import com.android.core.designsystem.theme.Success500
import com.android.core.designsystem.theme.Warning700
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus

/** Semantic status colors for the CBT feature, sourced from the shared design system. */
internal object ExamColors {
    val Success = Success500
    val Warning = Warning700
    val Info = Info500
    val Muted = Secondary500
}

internal data class ExamStatusVisual(val label: String, val color: Color)

/**
 * The single "what should the student do next" signal for an exam card, derived from
 * [Exam.displayStatus] plus the student's own [Exam.attempt] — never displayStatus alone, since a
 * student who already started an ONGOING exam should show their attempt state, not "sedang berlangsung".
 *
 * Exception: an attempt can be left IN_PROGRESS forever — the backend never auto-transitions it
 * once the window closes (`Exam.dueAt`/`status=CLOSED`), it only stops accepting new answers. Once
 * [Exam.displayStatus] is FINISHED, an IN_PROGRESS attempt means the student ran out of time
 * without submitting, not that work is still ongoing.
 */
internal fun Exam.statusVisual(): ExamStatusVisual {
    val currentAttempt = attempt
    if (currentAttempt != null) {
        val expired = displayStatus == ExamDisplayStatus.FINISHED
        return when (currentAttempt.status) {
            ExamAttemptStatus.IN_PROGRESS ->
                if (expired) {
                    ExamStatusVisual("Waktu habis", ExamColors.Warning)
                } else {
                    ExamStatusVisual("Sedang dikerjakan", ExamColors.Info)
                }
            ExamAttemptStatus.SUBMITTED -> ExamStatusVisual("Menunggu penilaian", ExamColors.Warning)
            ExamAttemptStatus.GRADED -> ExamStatusVisual("Selesai dinilai", ExamColors.Success)
            ExamAttemptStatus.LOCKED -> ExamStatusVisual("Terkunci", ExamColors.Muted)
        }
    }

    return when (displayStatus) {
        ExamDisplayStatus.NOT_STARTED -> ExamStatusVisual("Belum tersedia", ExamColors.Muted)
        ExamDisplayStatus.SCHEDULED -> ExamStatusVisual("Terjadwal", ExamColors.Muted)
        ExamDisplayStatus.ONGOING -> ExamStatusVisual("Belum dikerjakan", ExamColors.Warning)
        ExamDisplayStatus.FINISHED -> ExamStatusVisual("Berakhir", ExamColors.Muted)
    }
}

/**
 * Coarse triage bucket for the roster list — same "attempt overrides displayStatus" reasoning as
 * [statusVisual], but collapsed to "what should the student do" rather than the precise label.
 */
internal enum class ExamListSection(val title: String, val color: Color) {
    ACTION_NEEDED("Perlu Dikerjakan", ExamColors.Warning),
    SCHEDULED("Terjadwal", ExamColors.Muted),
    DONE("Selesai", ExamColors.Success),
}

internal fun Exam.listSection(): ExamListSection {
    val currentAttempt = attempt
    if (currentAttempt != null) {
        val expired = displayStatus == ExamDisplayStatus.FINISHED
        return when (currentAttempt.status) {
            ExamAttemptStatus.IN_PROGRESS ->
                if (expired) ExamListSection.DONE else ExamListSection.ACTION_NEEDED
            ExamAttemptStatus.SUBMITTED,
            ExamAttemptStatus.GRADED,
            ExamAttemptStatus.LOCKED,
            -> ExamListSection.DONE
        }
    }

    return when (displayStatus) {
        ExamDisplayStatus.NOT_STARTED, ExamDisplayStatus.SCHEDULED -> ExamListSection.SCHEDULED
        ExamDisplayStatus.ONGOING -> ExamListSection.ACTION_NEEDED
        ExamDisplayStatus.FINISHED -> ExamListSection.DONE
    }
}

@Composable
internal fun ExamStatusChip(
    exam: Exam,
    modifier: Modifier = Modifier,
) {
    val visual = exam.statusVisual()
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
