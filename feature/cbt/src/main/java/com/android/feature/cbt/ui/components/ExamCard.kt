package com.android.feature.cbt.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.ui.util.ExamDateUtils

/**
 * An exam tile in the student's roster list. The leading tile carries two layers of status at
 * once: its icon shape is the coarse bucket ([ExamListSection.icon] — pencil/hourglass/check, the
 * same shape as that bucket's section header), its tint is the precise per-exam nuance from
 * [statusVisual] — e.g. two "Selesai" cards can share the check icon but differ in color between a
 * graded (green) and still-ungraded (amber) submission.
 */
@Composable
fun ExamCard(
    exam: Exam,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visual = exam.statusVisual()

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, DividerLight),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(visual.color.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = exam.listSection().icon,
                        contentDescription = null,
                        tint = visual.color,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = exam.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        ExamStatusChip(exam = exam)
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${exam.subjectName} • ${exam.ownerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (exam.isScheduled && exam.openAt != null && exam.dueAt != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${ExamDateUtils.windowDateTime(exam.openAt)} — ${ExamDateUtils.windowDateTime(exam.dueAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = DividerLight)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = null,
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(text = "${exam.questionCount} Soal", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)

                    exam.durationMinutes?.let {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(text = "$it Menit", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                    }
                }

                val attempt = exam.attempt
                if (attempt != null && attempt.status == ExamAttemptStatus.GRADED && exam.showResults) {
                    ScoreBadge(score = attempt.totalScore)
                }
            }
        }
    }
}

/** A "graded paper stamp": the score in a colored badge, echoing [ExamStatusChip]'s pill treatment. */
@Composable
private fun ScoreBadge(score: Int?, modifier: Modifier = Modifier) {
    Text(
        text = "Nilai ${score ?: "-"}",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = ExamColors.Success,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(ExamColors.Success.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
