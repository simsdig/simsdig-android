package com.android.feature.lms.ui.quizattempt

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success500
import com.android.core.question.model.Question
import com.android.core.question.ui.QuestionAnswerField
import com.android.core.question.ui.QuestionRichText
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.ui.components.LmsCard
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.ui.components.formatDateTime

/**
 * Shown once an attempt is submitted — both right after the taking flow and when reopening a
 * finished attempt from the detail screen. Leads with the outcome (the normalized score once graded
 * and the quiz reveals results, otherwise a "waiting to be graded" note), then, when results are
 * revealed, a per-question review of what was answered and whether it was right.
 */
@Composable
fun QuizResultBody(
    uiState: QuizAttemptUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (uiState.isLockedOut) {
            LockedSummary()
        } else {
            OutcomeSummary(uiState)
        }

        if (uiState.showResults && !uiState.isLockedOut && uiState.questions.isNotEmpty()) {
            uiState.questions.forEachIndexed { index, question ->
                ReviewCard(uiState = uiState, question = question, number = index + 1)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun OutcomeSummary(uiState: QuizAttemptUiState) {
    val isGraded = uiState.status == QuizAttemptStatus.GRADED
    val score = uiState.totalScore
    val passing = uiState.quiz?.passingScore
    val tint = when (uiState.isPassing) {
        true -> Success500
        false -> Error
        null -> MaterialTheme.colorScheme.primary
    }

    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = when {
                    !isGraded -> Icons.Filled.HourglassEmpty
                    uiState.isPassing == false -> Icons.Filled.Cancel
                    else -> Icons.Filled.CheckCircle
                },
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(56.dp),
            )

            when {
                uiState.showResults && isGraded && score != null -> {
                    Text(
                        text = "Nilai kamu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = score.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = tint,
                    )
                    passing?.let {
                        Text(
                            text = if (score >= it) "Lulus" else "Belum lulus",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (score >= it) Success500 else Error,
                        )
                        Text(
                            text = "Nilai lulus $it",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                !isGraded -> {
                    Text(
                        text = "Menunggu penilaian",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Jawaban kamu sudah dikumpulkan dan menunggu dinilai pengajar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                // Graded, but the quiz withholds results — say so rather than showing a blank card.
                else -> Text(
                    text = "Jawaban kamu sudah dikumpulkan.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }

            uiState.submittedAt?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = "Dikumpulkan ${formatDateTime(it)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A strict quiz locked at its app-switch limit (SG-253). Scored like a submit, but the score stays
 * hidden: a teacher can reopen the attempt with the same answers, and then it continues.
 */
@Composable
private fun LockedSummary() {
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = LmsColors.Danger,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = "Kuis Terkunci",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Kuis ini dikunci karena kamu melebihi batas keluar dari aplikasi. " +
                    "Jawabanmu tetap tersimpan; hubungi guru untuk membuka kembali.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * One reviewed question: the stem, the student's own answer rendered through the same field the
 * taking screen uses (disabled, so it reads back exactly as it was given), and the grading the
 * server chose to reveal.
 */
@Composable
private fun ReviewCard(
    uiState: QuizAttemptUiState,
    question: Question,
    number: Int,
) {
    val grading = uiState.grading[question.id]
    val response = uiState.answers[question.id]

    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Soal $number",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.weight(1f))
                if (uiState.showPoints) {
                    val earned = grading?.earnedPoints
                    val total = question.points
                    if (earned != null && total != null) {
                        Text(
                            text = "$earned / $total poin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                }
                val isCorrect = grading?.isCorrect
                if (isCorrect != null) {
                    Icon(
                        imageVector = if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                        contentDescription = if (isCorrect) "Benar" else "Salah",
                        tint = if (isCorrect) Success500 else Error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            QuestionRichText(html = question.text, modifier = Modifier.fillMaxWidth())

            if (response != null) {
                QuestionAnswerField(
                    question = question,
                    response = response,
                    enabled = false,
                    onResponseChange = {},
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val feedback = grading?.feedback
            if (!feedback.isNullOrBlank()) {
                FeedbackBlock(feedback)
            }
        }
    }
}

@Composable
private fun FeedbackBlock(feedback: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LmsColors.Muted.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "Catatan pengajar",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = LmsColors.Muted,
        )
        Text(
            text = feedback,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
