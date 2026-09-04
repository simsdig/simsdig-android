package com.android.core.question.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType
import com.android.core.question.model.initialResponseFor

/*
 * Every one of the nine question types (CR-422) at phone width and at both tablet widths, in the
 * card the exam runner and the LMS quiz put them in — the only verification these fields get before
 * a device pass, since :core:question has no instrumented tests and no tablet is attached.
 *
 * The image-bearing variants render Coil's loading placeholder rather than a picture: a @Preview has
 * no network, so what they show is the space a figure is given and how the row around it is laid
 * out, which is the part rememberQuestionImageMaxHeight changes.
 */

private val sampleOptions = listOf(
    QuestionOption(id = "a", text = "12"),
    QuestionOption(id = "b", text = "24"),
    QuestionOption(id = "c", text = "36"),
    QuestionOption(id = "d", text = "48"),
)

private val longOptions = listOf(
    QuestionOption(
        id = "a",
        text = "Karena tekanan uap jenuh air pada suhu ruang lebih rendah daripada tekanan " +
            "atmosfer, sehingga penguapan hanya terjadi di permukaan.",
    ),
    QuestionOption(
        id = "b",
        text = "Karena kalor laten penguapan air jauh lebih besar daripada kalor laten peleburannya.",
    ),
    QuestionOption(
        id = "c",
        text = "Karena gaya kohesi antarmolekul air melemah ketika suhunya dinaikkan mendekati " +
            "titik didih pada tekanan tetap.",
    ),
)

private val imageOptions = listOf(
    QuestionOption(id = "a", text = "<img src=\"https://example.test/grafik-a.png\" alt=\"Grafik A\">"),
    QuestionOption(id = "b", text = "<img src=\"https://example.test/grafik-b.png\" alt=\"Grafik B\">"),
)

private fun sampleQuestion(
    type: QuestionType,
    text: String,
    options: List<QuestionOption> = emptyList(),
    matchingLeft: List<QuestionOption> = emptyList(),
    matchingRight: List<QuestionOption> = emptyList(),
    orderingItems: List<QuestionOption> = emptyList(),
    blankIds: List<String> = emptyList(),
    numericUnit: String? = null,
) = Question(
    id = "q-${type.name}",
    order = 1,
    type = type,
    text = text,
    options = options,
    matchingLeft = matchingLeft,
    matchingRight = matchingRight,
    orderingItems = orderingItems,
    blankIds = blankIds,
    numericUnit = numericUnit,
)

/** Indonesian label for the type badge, matching the one the runner puts on the card. */
private fun QuestionType.previewLabel(): String = when (this) {
    QuestionType.MULTIPLE_CHOICE -> "Pilihan Ganda"
    QuestionType.MULTIPLE_ANSWER -> "Pilihan Ganda Kompleks"
    QuestionType.TRUE_FALSE -> "Benar / Salah"
    QuestionType.SHORT_ANSWER -> "Isian Singkat"
    QuestionType.MATCHING -> "Menjodohkan"
    QuestionType.ORDERING -> "Mengurutkan"
    QuestionType.FILL_BLANK -> "Isian Rumpang"
    QuestionType.NUMERIC -> "Isian Angka"
    QuestionType.ESSAY -> "Esai"
}

/**
 * The exam runner's question card, reproduced here so a preview shows the field in the container it
 * actually ships in — bounded at [Dimens.MAX_CONTENT_WIDTH] and centred, exactly as
 * `ExamRunnerContent` bounds it.
 */
@Composable
private fun PreviewQuestionCard(question: Question, response: AnswerResponse = initialResponseFor(question)) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING)
            .contentWidth()
            .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .padding(Dimens.CONTENT_HORIZONTAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = question.type.previewLabel(),
            style = MaterialTheme.typography.labelSmall,
            color = Primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Primary.copy(alpha = 0.10f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
        QuestionRichText(
            html = question.text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        QuestionAnswerField(
            question = question,
            response = response,
            enabled = true,
            onResponseChange = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun MultipleChoiceFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.MULTIPLE_CHOICE,
                text = "Berapa hasil dari 6 × 4?",
                options = sampleOptions,
            ),
            response = AnswerResponse.SingleChoice("b"),
        )
    }
}

/** The long-option variant: what a full-sentence option does with the width it is given. */
@AdaptivePreviews
@Composable
private fun MultipleChoiceLongOptionsFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.MULTIPLE_CHOICE,
                text = "Mengapa air menguap jauh di bawah titik didihnya?",
                options = longOptions,
            ),
        )
    }
}

/** The image-bearing variant (CR-579): each option is an `<img>` rather than words. */
@AdaptivePreviews
@Composable
private fun MultipleChoiceImageOptionsFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.MULTIPLE_CHOICE,
                text = "<p>Grafik mana yang menggambarkan gerak lurus berubah beraturan?</p>" +
                    "<img src=\"https://example.test/soal-glbb.png\" alt=\"Diagram soal\">",
                options = imageOptions,
            ),
        )
    }
}

@AdaptivePreviews
@Composable
private fun MultipleAnswerFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.MULTIPLE_ANSWER,
                text = "Pilih semua bilangan yang merupakan kelipatan 12.",
                options = sampleOptions,
            ),
            response = AnswerResponse.MultipleChoice(setOf("b", "c")),
        )
    }
}

@AdaptivePreviews
@Composable
private fun TrueFalseFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.TRUE_FALSE,
                text = "Setiap bilangan prima lebih besar dari 2 adalah bilangan ganjil.",
            ),
            response = AnswerResponse.TrueFalseAnswer(true),
        )
    }
}

@AdaptivePreviews
@Composable
private fun ShortAnswerFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.SHORT_ANSWER,
                text = "Siapa penulis novel <i>Bumi Manusia</i>?",
            ),
            response = AnswerResponse.ShortAnswer("Pramoedya Ananta Toer"),
        )
    }
}

@AdaptivePreviews
@Composable
private fun MatchingFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.MATCHING,
                text = "Jodohkan setiap ibu kota dengan provinsinya.",
                matchingLeft = listOf(
                    QuestionOption(id = "l1", text = "Samarinda"),
                    QuestionOption(id = "l2", text = "Pontianak"),
                    QuestionOption(id = "l3", text = "Banjarmasin"),
                ),
                matchingRight = listOf(
                    QuestionOption(id = "r1", text = "Kalimantan Timur"),
                    QuestionOption(id = "r2", text = "Kalimantan Barat"),
                    QuestionOption(id = "r3", text = "Kalimantan Selatan"),
                ),
            ),
            response = AnswerResponse.Matching(mapOf("l1" to "r1")),
        )
    }
}

@AdaptivePreviews
@Composable
private fun OrderingFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.ORDERING,
                text = "Urutkan tahapan siklus air dari yang paling awal.",
                orderingItems = listOf(
                    QuestionOption(id = "o1", text = "Evaporasi"),
                    QuestionOption(id = "o2", text = "Kondensasi"),
                    QuestionOption(id = "o3", text = "Presipitasi"),
                    QuestionOption(id = "o4", text = "Infiltrasi"),
                ),
            ),
        )
    }
}

@AdaptivePreviews
@Composable
private fun FillBlankFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.FILL_BLANK,
                text = "Proklamasi Kemerdekaan dibacakan pada tanggal ___ bulan ___ tahun ___.",
                blankIds = listOf("b1", "b2", "b3"),
            ),
            response = AnswerResponse.FillBlank(mapOf("b1" to "17")),
        )
    }
}

@AdaptivePreviews
@Composable
private fun NumericFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PreviewQuestionCard(
            question = sampleQuestion(
                type = QuestionType.NUMERIC,
                text = "Berapa massa jenis air pada suhu 4 °C?",
                numericUnit = "kg/m³",
            ),
            response = AnswerResponse.Numeric(1000.0),
        )
    }
}

@AdaptivePreviews
@Composable
private fun EssayFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            PreviewQuestionCard(
                question = sampleQuestion(
                    type = QuestionType.ESSAY,
                    text = "Jelaskan pengaruh letak geografis Indonesia terhadap keragaman budayanya.",
                ),
            )
        }
    }
}
