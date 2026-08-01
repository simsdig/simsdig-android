package com.android.feature.cbt.ui.examresult

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary500
import com.android.core.designsystem.theme.Success500
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning700
import com.android.feature.cbt.domain.model.ExamAnswerGrading
import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.model.ExamOption
import com.android.feature.cbt.domain.model.ExamQuestion
import com.android.feature.cbt.domain.model.ExamQuestionType
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.feature.cbt.ui.components.ExamRichText
import com.android.feature.cbt.ui.util.ExamRichContent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamResultContent(
    uiState: ExamResultUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.effectiveLocked) "Ujian Terkunci" else "Hasil Ujian",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                uiState.isLoading && uiState.status == null -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Primary)
                }

                uiState.error != null && uiState.status == null -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CbtErrorState(message = uiState.error, onRetry = onRetry)
                }

                uiState.effectiveLocked -> ResultMessageState(
                    icon = Icons.Filled.Lock,
                    color = Secondary500,
                    title = "Ujian Terkunci",
                    message = "Ujian ini dikunci karena kamu melebihi batas keluar dari aplikasi selama " +
                        "ujian. Jawabanmu tetap tersimpan dan sudah dinilai; hubungi pengawas ujian " +
                        "untuk membuka kembali.",
                )

                uiState.isWaitingForGrading -> ResultMessageState(
                    icon = Icons.Filled.HourglassEmpty,
                    color = Warning700,
                    title = "Menunggu Penilaian",
                    message = "Jawabanmu sudah tersimpan. Hasilnya akan tampil di sini setelah " +
                        "pengajar selesai menilai.",
                )

                uiState.isHiddenByTeacher -> ResultMessageState(
                    icon = Icons.Filled.VisibilityOff,
                    color = Secondary500,
                    title = "Hasil Tidak Ditampilkan",
                    message = "Pengajar tidak menampilkan hasil untuk ujian ini.",
                )

                uiState.resultsVisible -> ExamResultBody(uiState = uiState)

                else -> ResultMessageState(
                    icon = Icons.Filled.HourglassEmpty,
                    color = Secondary500,
                    title = "Hasil Belum Tersedia",
                    message = "Hasil ujian ini belum bisa ditampilkan.",
                )
            }
        }
    }
}

@Composable
private fun ResultMessageState(
    icon: ImageVector,
    color: Color,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.10f))
                    .padding(20.dp)
                    .size(40.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ExamResultBody(uiState: ExamResultUiState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        if (uiState.totalScore != null) {
            ScoreCard(totalScore = uiState.totalScore, passingScore = uiState.passingScore)
        }

        uiState.questions.forEachIndexed { index, question ->
            QuestionResultCard(
                number = index + 1,
                question = question,
                response = uiState.answers[question.id],
                grading = uiState.gradingFor(question),
                showPoints = uiState.showPoints,
            )
        }
    }
}

@Composable
private fun ScoreCard(totalScore: Int, passingScore: Int?, modifier: Modifier = Modifier) {
    val passed = passingScore == null || totalScore >= passingScore
    val color = if (passed) Success500 else Error

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "Nilai Kamu", style = MaterialTheme.typography.labelMedium, color = TextSecondaryLight)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$totalScore",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        if (passingScore != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (passed) "Lulus • Nilai kelulusan $passingScore" else "Belum lulus • Nilai kelulusan $passingScore",
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Indonesian label for the small type badge on a question card — mirrors the runner's own, kept as
 *  a separate private copy since that one lives in a different, unrelated file. */
private fun ExamQuestionType.label(): String = when (this) {
    ExamQuestionType.MULTIPLE_CHOICE -> "Pilihan Ganda"
    ExamQuestionType.MULTIPLE_ANSWER -> "Pilihan Ganda Kompleks"
    ExamQuestionType.TRUE_FALSE -> "Benar / Salah"
    ExamQuestionType.SHORT_ANSWER -> "Isian Singkat"
    ExamQuestionType.MATCHING -> "Menjodohkan"
    ExamQuestionType.ORDERING -> "Mengurutkan"
    ExamQuestionType.FILL_BLANK -> "Isian Rumpang"
    ExamQuestionType.NUMERIC -> "Isian Angka"
    ExamQuestionType.ESSAY -> "Esai"
}

@Composable
private fun QuestionResultCard(
    number: Int,
    question: ExamQuestion,
    response: ExamAnswerResponse?,
    grading: ExamAnswerGrading,
    showPoints: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .padding(Dimens.CONTENT_HORIZONTAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Soal $number",
                    style = MaterialTheme.typography.labelSmall,
                    color = Primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Primary.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = question.type.label(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryLight,
                )
            }
            if (grading.isCorrect != null) {
                Icon(
                    imageVector = if (grading.isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                    contentDescription = if (grading.isCorrect) "Benar" else "Salah",
                    tint = if (grading.isCorrect) Success500 else Error,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        ExamRichText(
            html = question.text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )

        Column {
            Text(text = "Jawabanmu", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
            // A chosen option can be an image or a formula, so it is replayed through the same
            // renderer the attempt screen used; every other answer type is plain text by contract.
            val chosenOptions = chosenOptions(question, response)
            if (chosenOptions != null) {
                chosenOptions.forEach { option ->
                    ExamRichText(html = option.text, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Text(
                    text = describeAnswer(question, response),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryLight,
                )
            }
        }

        if (showPoints && grading.earnedPoints != null) {
            val pointsLabel = question.points?.let { "${grading.earnedPoints} dari $it poin" }
                ?: "${grading.earnedPoints} poin"
            Text(
                text = pointsLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (grading.isCorrect == false) Error else Success500,
            )
        }

        if (!grading.feedback.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .background(Secondary500.copy(alpha = 0.08f))
                    .padding(12.dp),
            ) {
                Text(
                    text = "Catatan pengajar",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Secondary500,
                )
                Spacer(Modifier.height(2.dp))
                Text(text = grading.feedback, style = MaterialTheme.typography.bodySmall, color = TextSecondaryLight)
            }
        }
    }
}

/**
 * The options the student picked, when the question is one whose options carry rich content
 * (MULTIPLE_CHOICE / MULTIPLE_ANSWER, CR-579). Null for every other type — including MATCHING and
 * ORDERING, whose items stayed plain text — and for an unanswered question, both of which fall back
 * to [describeAnswer].
 */
private fun chosenOptions(question: ExamQuestion, response: ExamAnswerResponse?): List<ExamOption>? {
    val selectedIds = when (response) {
        is ExamAnswerResponse.SingleChoice -> listOfNotNull(response.selectedOptionId)
        is ExamAnswerResponse.MultipleChoice -> response.selectedOptionIds.toList()
        else -> return null
    }
    if (question.type != ExamQuestionType.MULTIPLE_CHOICE && question.type != ExamQuestionType.MULTIPLE_ANSWER) {
        return null
    }
    return selectedIds
        .mapNotNull { id -> question.options.find { it.id == id } }
        .takeIf { it.isNotEmpty() }
}

/**
 * A plain-text summary of the student's own response, for a read-only review. There is no correct
 * answer to reveal alongside it — the server never sends `answerKey` to a student, on any surface.
 */
private fun describeAnswer(question: ExamQuestion, response: ExamAnswerResponse?): String {
    if (response == null) return "Tidak dijawab"
    return when (response) {
        is ExamAnswerResponse.SingleChoice ->
            question.options.find { it.id == response.selectedOptionId }
                ?.let { ExamRichContent.plainText(it.text) }
                ?.takeIf { it.isNotBlank() } ?: "Tidak dijawab"

        is ExamAnswerResponse.MultipleChoice -> response.selectedOptionIds
            .mapNotNull { id -> question.options.find { it.id == id }?.let { ExamRichContent.plainText(it.text) } }
            .filter { it.isNotBlank() }
            .takeIf { it.isNotEmpty() }
            ?.joinToString(", ") ?: "Tidak dijawab"

        is ExamAnswerResponse.TrueFalseAnswer -> when (response.value) {
            true -> "Benar"
            false -> "Salah"
            null -> "Tidak dijawab"
        }

        is ExamAnswerResponse.ShortAnswer -> response.text.takeIf { it.isNotBlank() } ?: "Tidak dijawab"

        is ExamAnswerResponse.Matching -> question.matchingLeft
            .mapNotNull { left ->
                val rightId = response.pairs[left.id] ?: return@mapNotNull null
                val rightText = question.matchingRight.find { it.id == rightId }?.text ?: return@mapNotNull null
                "${left.text} → $rightText"
            }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n") ?: "Tidak dijawab"

        is ExamAnswerResponse.Ordering -> response.order
            .mapIndexedNotNull { index, id ->
                question.orderingItems.find { it.id == id }?.text?.let { "${index + 1}. $it" }
            }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n") ?: "Tidak dijawab"

        is ExamAnswerResponse.FillBlank -> question.blankIds
            .takeIf { it.isNotEmpty() }
            ?.mapIndexed { index, id -> "Isian ${index + 1}: ${response.blanks[id]?.takeIf { it.isNotBlank() } ?: "-"}" }
            ?.joinToString("\n") ?: "Tidak dijawab"

        is ExamAnswerResponse.Numeric -> response.value?.let { value ->
            val formatted = if (value == value.toLong().toDouble()) "${value.toLong()}" else "$value"
            question.numericUnit?.let { unit -> "$formatted $unit" } ?: formatted
        } ?: "Tidak dijawab"

        is ExamAnswerResponse.Essay ->
            ExamRichContent.plainText(response.text).takeIf { it.isNotBlank() } ?: "Tidak dijawab"
    }
}
