package com.android.feature.cbt.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Success500
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.ui.util.ExamDateUtils

/** An exam tile in the student's roster list: title, subject/teacher, schedule window and status. */
@Composable
fun ExamCard(
    exam: Exam,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, DividerLight),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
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

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = DividerLight)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val details = buildString {
                    append("${exam.questionCount} Soal")
                    exam.durationMinutes?.let { append(" • $it Menit") }
                }
                Text(text = details, style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)

                val attempt = exam.attempt
                if (attempt != null && attempt.status == ExamAttemptStatus.GRADED && exam.showResults) {
                    Text(
                        text = "Nilai ${attempt.totalScore ?: "-"}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Success500,
                    )
                }
            }
        }
    }
}
