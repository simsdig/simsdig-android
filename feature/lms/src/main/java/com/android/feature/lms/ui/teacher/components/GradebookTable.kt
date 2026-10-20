package com.android.feature.lms.ui.teacher.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.domain.model.GradebookItem
import com.android.feature.lms.domain.model.GradebookItemKind
import com.android.feature.lms.domain.model.GradebookRow
import com.android.feature.lms.domain.model.ProgressTotals
import com.android.feature.lms.domain.model.StudentProgress

/**
 * One student's grades AND learning progress, as a single tap-to-expand card instead of two
 * separate lists — the average score (what a teacher scans for first) plus a quiet progress glance
 * are always visible; tapping in reveals the full "Progres Belajar" breakdown followed by the
 * per-quiz/assignment score list, so a teacher never has to cross-reference two sections to see the
 * whole picture for one student. [progress] is null when the progress report has no row for this
 * student (e.g. still loading, or the roster diverges) — the card then falls back to grades-only,
 * same as before the merge. Score coloring reuses the app's existing 3-band Error/Warning/Success
 * rule (same thresholds used for course/material progress elsewhere), applied to each score's own
 * score/maxScore ratio, and to the progress percentage itself. An auto-zero (a hand-in missed past
 * its deadline, see [GradebookCell.Missing]) adds a "Tidak mengumpulkan" hint so it never reads as
 * a 0 the teacher gave, and each item leads with its short label ("Tugas 1") over its full title.
 */
@Composable
fun GradebookStudentCard(
    row: GradebookRow,
    items: List<GradebookItem>,
    progress: StudentProgress?,
    totals: ProgressTotals,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val average = row.average?.let { Math.round(it).toInt() }
    val averageColor = average?.let { scoreBandColor(it, 100) } ?: TextSecondaryLight
    val expandable = items.isNotEmpty() || progress != null
    val rotation by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "gradebookChevron")

    Surface(
        modifier = modifier.fillMaxWidth().border(1.dp, DividerLight, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (expandable) it.clickable { expanded = !expanded } else it }
                    .padding(13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MemberAvatar(imageUrl = row.student.imageUrl)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.student.name.ifBlank { "-" },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (progress != null) {
                        Spacer(Modifier.height(5.dp))
                        ProgressGlance(percent = progress.progress.coerceIn(0, 100))
                    }
                }
                Spacer(Modifier.width(8.dp))
                AverageBadge(average = average, color = averageColor)
                if (expandable) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) "Sembunyikan detail" else "Lihat detail nilai dan progres",
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rotation },
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 13.dp)) {
                    HorizontalDivider(color = DividerLight.copy(alpha = 0.5f))
                    if (progress != null) {
                        Spacer(Modifier.height(12.dp))
                        ProgressDetail(progress = progress, totals = totals)
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = DividerLight.copy(alpha = 0.5f))
                    }
                    if (items.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Rincian Nilai",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondaryLight,
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items.forEach { item ->
                                GradebookItemRow(item = item, cell = gradebookCell(row.scores[item.id], item.id in row.missing))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Compact subtitle under the student's name in the collapsed card — a quiet at-a-glance signal so a teacher can spot low progress without expanding every row. */
@Composable
private fun ProgressGlance(percent: Int) {
    val color = scoreBandColor(percent, 100)
    Row(verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.width(44.dp).height(4.dp).clip(RoundedCornerShape(50)),
            color = color,
            trackColor = color.copy(alpha = 0.15f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Progres $percent%",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondaryLight,
        )
    }
}

/** Full "Progres Belajar" breakdown shown inside the expanded card, above the per-item score list. */
@Composable
private fun ProgressDetail(progress: StudentProgress, totals: ProgressTotals) {
    val percent = progress.progress.coerceIn(0, 100)
    val color = scoreBandColor(percent, 100)

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Progres Belajar",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondaryLight,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = color,
            )
        }
        Spacer(Modifier.height(6.dp))
        ProgressBar(fraction = percent / 100f, color = color)

        val hasBreakdown = totals.materials > 0 || totals.quizzes > 0 || totals.assignments > 0
        if (hasBreakdown) {
            Spacer(Modifier.height(8.dp))
            BreakdownRow(progress = progress, totals = totals)
        }
    }
}

@Composable
private fun AverageBadge(average: Int?, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = average?.toString() ?: "-",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

@Composable
private fun GradebookItemRow(item: GradebookItem, cell: GradebookCell) {
    val score = when (cell) {
        GradebookCell.Empty -> null
        GradebookCell.Missing -> 0
        is GradebookCell.Scored -> cell.score
    }
    val color = when (cell) {
        GradebookCell.Empty -> TextSecondaryLight
        GradebookCell.Missing -> Error
        is GradebookCell.Scored -> scoreBandColor(cell.score, item.maxScore)
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (item.kind == GradebookItemKind.QUIZ) Icons.Filled.Quiz else Icons.AutoMirrored.Filled.Assignment,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.shortTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The short label leads; the full title stays readable on the line beneath it.
            if (item.shortTitle != item.title && item.title.isNotBlank()) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = when {
                    score == null -> "-"
                    item.maxScore != 100 -> "$score/${item.maxScore}"
                    else -> "$score"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
            if (cell == GradebookCell.Missing) {
                Text(
                    text = "Tidak mengumpulkan",
                    style = MaterialTheme.typography.labelSmall,
                    color = Error,
                )
            }
        }
    }
}

/** Same 3-band rule used for course/material progress elsewhere (Error &lt;30%, Warning &lt;70%, else Success), applied to a score's own score/maxScore ratio. */
@Composable
private fun scoreBandColor(score: Int, maxScore: Int): Color {
    val percent = if (maxScore > 0) (score * 100 / maxScore) else 0
    return when {
        percent < 30 -> Error
        percent < 70 -> Warning
        else -> Success
    }
}
