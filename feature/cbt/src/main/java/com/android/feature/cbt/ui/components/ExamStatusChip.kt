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

internal object ExamColors {
    val Success = Success500
    val Warning = Warning700
    val Info = Info500
    val Muted = Secondary500

    val Danger = Error500
}

internal data class ExamStatusVisual(val label: String, val color: Color)

internal fun Exam.statusVisual(): ExamStatusVisual = examStatusVisual(displayStatus, attempt?.status)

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

internal enum class ExamListSection(val title: String, val color: Color, val icon: ImageVector) {
    ACTION_NEEDED("Perlu Dikerjakan", ExamColors.Warning, Icons.Filled.EditNote),
    SCHEDULED("Terjadwal", ExamColors.Muted, Icons.Filled.HourglassTop),
    DONE("Selesai", ExamColors.Success, Icons.Filled.TaskAlt),
}

internal fun Exam.listSection(): ExamListSection = examListSection(displayStatus, attempt?.status)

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
