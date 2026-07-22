package com.android.feature.lms.ui.teacher.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.domain.model.ProgressTotals
import com.android.feature.lms.domain.model.StudentProgress

/**
 * A student's aggregate progress (materi + kuis + tugas) for the Progres tab, plus a per-category
 * breakdown line (x/total materi, kuis, tugas) — data the report already carries but previously went
 * unused, leaving only the bare percentage on screen.
 */
@Composable
fun StudentProgressRow(progress: StudentProgress, totals: ProgressTotals, modifier: Modifier = Modifier) {
    val percent = progress.progress.coerceIn(0, 100)
    val color = when {
        percent < 30 -> Error
        percent < 70 -> Warning
        else -> Success
    }
    val hasBreakdown = totals.materials > 0 || totals.quizzes > 0 || totals.assignments > 0

    Surface(
        modifier = modifier.fillMaxWidth().border(1.dp, DividerLight, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MemberAvatar(imageUrl = progress.student.imageUrl)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = progress.student.name.ifBlank { "-" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                ProgressBar(fraction = percent / 100f, color = color)
                if (hasBreakdown) {
                    Spacer(Modifier.height(6.dp))
                    BreakdownRow(progress = progress, totals = totals)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = color,
            )
        }
    }
}

@Composable
private fun BreakdownRow(progress: StudentProgress, totals: ProgressTotals) {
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
private fun ProgressBar(fraction: Float, color: Color) {
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
        color = color,
        trackColor = color.copy(alpha = 0.15f),
    )
}
