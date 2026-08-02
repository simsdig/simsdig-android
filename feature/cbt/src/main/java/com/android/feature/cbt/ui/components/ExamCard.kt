package com.android.feature.cbt.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.ui.util.ExamDateUtils
import java.time.LocalDateTime

/**
 * An exam tile in the student's roster list, laid out like the exam schedule pinned outside the
 * office: a date block on the left, the exam itself on the right.
 *
 * The date block is the point. Two exams differ by *when* far more often than by anything else, and
 * a student opening this screen is nearly always asking that question — so the date is set as a
 * numeral the eye can run down the list, not buried in a grey sentence. The block is tinted with
 * the same status color as the card's pill, which lets it double as the legend.
 */
@Composable
internal fun ExamCard(
    exam: Exam,
    now: LocalDateTime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visual = exam.statusVisual()
    val countdown = exam.countdown(now)
    val accent = countdown?.color ?: visual.color

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, DividerLight),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // The date block is the accent, rather than a separate rule beside it: one element
            // instead of two, and the ~15dp it gives back all goes to the text, which is the part
            // that was running out of room.
            ExamDateColumn(exam = exam, accent = accent)

            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 14.dp)) {
                Text(
                    text = exam.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "${exam.subjectName} · ${exam.ownerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = exam.metaLine(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                // The countdown takes a line of its own rather than sharing the footer with the
                // status pill: both are longest on exactly the card where both appear, and one of
                // them getting cut off there would be the worst possible place for it.
                if (countdown != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = countdown.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = countdown.color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = visual.label, color = visual.color)
                    val attempt = exam.attempt
                    if (attempt != null && attempt.status == ExamAttemptStatus.GRADED && exam.showResults) {
                        Spacer(Modifier.weight(1f))
                        ScoreBadge(score = attempt.totalScore)
                    }
                }
            }
        }
    }
}

/**
 * Date as a stack — weekday, day numeral, month — on a tint of the card's status color, which is
 * what makes a bucket recognizable while scrolling. An exam with no window has no date to set, so
 * the block holds its bucket's icon instead of an em dash: same width either way, so the column
 * runs straight down the list.
 */
@Composable
private fun ExamDateColumn(exam: Exam, accent: Color, modifier: Modifier = Modifier) {
    val date = exam.openAt ?: exam.dueAt

    Column(
        modifier = modifier
            .width(54.dp)
            .fillMaxHeight()
            .background(accent.copy(alpha = 0.10f))
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (date == null) {
            Icon(
                imageVector = exam.listSection().icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Bebas",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
            )
            return@Column
        }

        Text(
            text = ExamDateUtils.dayName(date).uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = accent.copy(alpha = 0.85f),
        )
        Text(
            text = "${date.dayOfMonth}",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
        Text(
            text = ExamDateUtils.monthName(date),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = accent.copy(alpha = 0.85f),
        )
    }
}

/** Window, question count and duration on one line — the facts that fit in a glance. */
private fun Exam.metaLine(): String = listOfNotNull(
    ExamDateUtils.window(openAt, dueAt),
    "$questionCount soal",
    durationMinutes?.let { "$it menit" },
).joinToString(" · ")

private data class ExamCountdown(val label: String, val color: Color)

/**
 * The one line that changes while the student is looking at the screen: how long until this exam
 * opens, or until the one they still owe closes. Kept to the last 24 hours and to exams they can
 * still act on — anywhere else it would be a number nobody is waiting on.
 */
private fun Exam.countdown(now: LocalDateTime): ExamCountdown? {
    if (listSection() == ExamListSection.DONE) return null

    return when (listSection()) {
        ExamListSection.ACTION_NEEDED -> dueAt
            ?.let { ExamDateUtils.timeUntil(now, it) }
            ?.let { left ->
                val closingSoon = java.time.Duration.between(now, dueAt).toMinutes() < 60
                ExamCountdown("Berakhir dalam $left", if (closingSoon) ExamColors.Danger else ExamColors.Warning)
            }

        ExamListSection.SCHEDULED -> openAt
            ?.let { ExamDateUtils.timeUntil(now, it) }
            ?.let { ExamCountdown("Mulai dalam $it", ExamColors.Info) }

        ExamListSection.DONE -> null
    }
}

/** A "graded paper stamp": the score in a colored badge, echoing [StatusPill]'s treatment. */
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
