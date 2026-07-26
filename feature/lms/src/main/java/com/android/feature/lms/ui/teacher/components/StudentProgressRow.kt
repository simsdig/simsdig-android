package com.android.feature.lms.ui.teacher.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.domain.model.ProgressTotals
import com.android.feature.lms.domain.model.StudentProgress

/**
 * Progress bar + per-category breakdown chips, shared by [GradebookStudentCard]'s expanded "Progres
 * Belajar" section — the Progres and Nilai tabs were merged into one per-student card, so this no
 * longer needs a standalone row of its own.
 */
@Composable
fun BreakdownRow(progress: StudentProgress, totals: ProgressTotals) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (totals.materials > 0) {
            BreakdownChip(icon = Icons.AutoMirrored.Filled.MenuBook, value = "${progress.materialsCompleted}/${totals.materials}")
        }
        if (totals.quizzes > 0) {
            BreakdownChip(icon = Icons.Filled.Quiz, value = "${progress.quizzesCompleted}/${totals.quizzes}")
        }
        if (totals.assignments > 0) {
            BreakdownChip(icon = Icons.AutoMirrored.Filled.Assignment, value = "${progress.assignmentsSubmitted}/${totals.assignments}")
        }
    }
}

@Composable
private fun BreakdownChip(icon: ImageVector, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = TextSecondaryLight, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(text = value, style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color) {
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
        color = color,
        trackColor = color.copy(alpha = 0.15f),
    )
}
