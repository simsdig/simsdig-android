package com.android.feature.cbt.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Error500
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

    /** Reserved for the last hour before a window closes — nothing else on these screens is red,
     *  so it keeps meaning "act now" rather than "warning" in general. */
    val Danger = Error500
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
internal fun Exam.statusVisual(): ExamStatusVisual = examStatusVisual(displayStatus, attempt?.status)

/**
 * Primitive form of [Exam.statusVisual], shared with screens that don't hold a full [Exam] —
 * e.g. the detail screen, which only carries [ExamDisplayStatus]/[ExamAttemptStatus] as nav args.
 */
internal fun examStatusVisual(displayStatus: ExamDisplayStatus, attemptStatus: ExamAttemptStatus?): ExamStatusVisual {
    if (attemptStatus != null) {
        val expired = displayStatus == ExamDisplayStatus.FINISHED
        return when (attemptStatus) {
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
 *
 * [icon] is the bucket's shape, recognizable at a glance across every card in the section; the
 * precise color nuance for a given exam still comes from [statusVisual] rather than [color] here.
 */
internal enum class ExamListSection(val title: String, val color: Color, val icon: ImageVector) {
    ACTION_NEEDED("Perlu Dikerjakan", ExamColors.Warning, Icons.Filled.EditNote),
    SCHEDULED("Terjadwal", ExamColors.Muted, Icons.Filled.HourglassTop),
    DONE("Selesai", ExamColors.Success, Icons.Filled.TaskAlt),
}

internal fun Exam.listSection(): ExamListSection = examListSection(displayStatus, attempt?.status)

/** Primitive form of [Exam.listSection] — see [examStatusVisual] for why this exists. */
internal fun examListSection(displayStatus: ExamDisplayStatus, attemptStatus: ExamAttemptStatus?): ExamListSection {
    if (attemptStatus != null) {
        val expired = displayStatus == ExamDisplayStatus.FINISHED
        return when (attemptStatus) {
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

/** The one status pill every CBT screen uses. Takes a label and a color rather than an [Exam] so
 *  the detail screen, which only has an [ExamStatusVisual] derived from nav args, renders the same
 *  chip as the list. */
@Composable
internal fun StatusPill(label: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
