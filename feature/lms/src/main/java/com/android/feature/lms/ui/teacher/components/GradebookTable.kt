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

/**
 * One student's grades, as a tap-to-expand card instead of a sideways-scrolling matrix — the
 * average (what a teacher scans for first) is always visible; the per-quiz/assignment breakdown
 * only appears once you tap in, so browsing the whole roster never needs horizontal scrolling or a
 * wide, dense table. Score coloring reuses the app's existing 3-band Error/Warning/Success rule
 * (same thresholds used for course/material progress elsewhere), applied to each score's own
 * score/maxScore ratio.
 */
@Composable
fun GradebookStudentCard(row: GradebookRow, items: List<GradebookItem>, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val average = row.average?.let { Math.round(it).toInt() }
    val averageColor = average?.let { scoreBandColor(it, 100) } ?: TextSecondaryLight
    val expandable = items.isNotEmpty()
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
                Text(
                    text = row.student.name.ifBlank { "-" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                AverageBadge(average = average, color = averageColor)
                if (expandable) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) "Sembunyikan detail" else "Lihat detail nilai",
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rotation },
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 13.dp)) {
                    HorizontalDivider(color = DividerLight.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items.forEach { item -> GradebookItemRow(item = item, score = row.scores[item.id]) }
                    }
                }
            }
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
private fun GradebookItemRow(item: GradebookItem, score: Int?) {
    val color = score?.let { scoreBandColor(it, item.maxScore) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (item.kind == GradebookItemKind.QUIZ) Icons.Filled.Quiz else Icons.AutoMirrored.Filled.Assignment,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = when {
                score == null -> "-"
                item.maxScore != 100 -> "$score/${item.maxScore}"
                else -> "$score"
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color ?: TextSecondaryLight,
        )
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
