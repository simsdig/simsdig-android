package com.android.core.question.data

import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.data.dto.BlankAnswerDto
import com.android.core.question.data.dto.MatchPairDto
import com.android.core.question.data.dto.QuestionContentDto
import com.android.core.question.data.dto.QuestionDto
import com.android.core.question.data.dto.QuestionOptionDto
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.NumericText
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType
import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive

object QuestionMappers {

    fun toQuestionOrNull(dto: QuestionDto): Question? {
        val questionId = dto.id ?: return null
        val questionType = QuestionType.entries.find { it.name == dto.type } ?: return null
        val questionText = dto.text?.takeIf { it.isNotBlank() } ?: return null
        val content = dto.content ?: QuestionContentDto()

        return Question(
            id = questionId,
            order = dto.order ?: 0,
            type = questionType,
            text = questionText,
            options = content.options.toOptionList(),
            matchingLeft = content.left.toOptionList(),
            matchingRight = content.right.toOptionList(),
            orderingItems = content.items.toOptionList(),
            blankIds = content.blanks.orEmpty().mapNotNull { it.id },
            numericUnit = content.unit?.takeIf { it.isNotBlank() },
            points = dto.points,
            pickLimit = dto.correctCount?.takeIf { questionType == QuestionType.MULTIPLE_ANSWER && it > 0 },
        )
    }

    private fun List<QuestionOptionDto>?.toOptionList(): List<QuestionOption> =
        orEmpty().mapNotNull { dto ->
            val optionId = dto.id ?: return@mapNotNull null
            val optionText = dto.text ?: return@mapNotNull null
            QuestionOption(id = optionId, text = optionText)
        }

    /** Needs [type]: "selected"/"value" are shared JSON fields only the paired question disambiguates. */
    fun toAnswerResponse(type: QuestionType, dto: AnswerResponseDto?): AnswerResponse? {
        if (dto == null) return null
        return when (type) {
            QuestionType.MULTIPLE_CHOICE -> AnswerResponse.SingleChoice(
                selectedOptionId = dto.selected?.takeIf { it.isJsonPrimitive }?.asString,
            )

            QuestionType.MULTIPLE_ANSWER -> AnswerResponse.MultipleChoice(
                selectedOptionIds = dto.selected?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { it.takeIf { element -> element.isJsonPrimitive }?.asString }
                    ?.toSet() ?: emptySet(),
            )

            QuestionType.TRUE_FALSE -> AnswerResponse.TrueFalseAnswer(
                value = dto.value?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean,
            )

            QuestionType.SHORT_ANSWER -> AnswerResponse.ShortAnswer(text = dto.text.orEmpty())

            QuestionType.MATCHING -> AnswerResponse.Matching(
                pairs = dto.pairs.orEmpty().mapNotNull { pair ->
                    val leftId = pair.leftId ?: return@mapNotNull null
                    val rightId = pair.rightId ?: return@mapNotNull null
                    leftId to rightId
                }.toMap(),
            )

            QuestionType.ORDERING -> AnswerResponse.Ordering(order = dto.order.orEmpty())

            QuestionType.FILL_BLANK -> AnswerResponse.FillBlank(
                blanks = dto.blanks.orEmpty().mapNotNull { blank ->
                    val blankId = blank.id ?: return@mapNotNull null
                    blankId to blank.text.orEmpty()
                }.toMap(),
            )

            QuestionType.NUMERIC -> AnswerResponse.Numeric(
                text = dto.value?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
                    ?.let { NumericText.format(it.asDouble) }.orEmpty(),
            )

            QuestionType.ESSAY -> dto.text.orEmpty().let { html ->
                AnswerResponse.Essay(text = EssayHtml.read(html), storedHtml = html)
            }
        }
    }

    fun toAnswerResponseDto(response: AnswerResponse): AnswerResponseDto = when (response) {
        is AnswerResponse.SingleChoice -> AnswerResponseDto(
            selected = response.selectedOptionId?.let { JsonPrimitive(it) },
        )

        is AnswerResponse.MultipleChoice -> AnswerResponseDto(
            selected = JsonArray().apply { response.selectedOptionIds.forEach { add(it) } },
        )

        is AnswerResponse.TrueFalseAnswer -> AnswerResponseDto(
            value = response.value?.let { JsonPrimitive(it) },
        )

        is AnswerResponse.ShortAnswer -> AnswerResponseDto(text = response.text)

        is AnswerResponse.Matching -> AnswerResponseDto(
            pairs = response.pairs.map { (leftId, rightId) -> MatchPairDto(leftId = leftId, rightId = rightId) },
        )

        is AnswerResponse.Ordering -> AnswerResponseDto(order = response.order)

        is AnswerResponse.FillBlank -> AnswerResponseDto(
            blanks = response.blanks.map { (id, text) -> BlankAnswerDto(id = id, text = text) },
        )

        is AnswerResponse.Numeric -> AnswerResponseDto(
            value = response.value?.let { JsonPrimitive(it) },
        )

        is AnswerResponse.Essay -> AnswerResponseDto(
            text = EssayHtml.write(response.text, response.storedHtml),
        )
    }
}
