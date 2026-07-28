package com.android.feature.cbt.data.mapper

import com.android.feature.cbt.data.remote.dto.ExamAnswerDto
import com.android.feature.cbt.data.remote.dto.ExamAnswerResponseDto
import com.android.feature.cbt.data.remote.dto.ExamAppSwitchResultDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDetailDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptSummaryDto
import com.android.feature.cbt.data.remote.dto.ExamBlankAnswerDto
import com.android.feature.cbt.data.remote.dto.ExamDetailDto
import com.android.feature.cbt.data.remote.dto.ExamMatchPairDto
import com.android.feature.cbt.data.remote.dto.ExamMeItemDto
import com.android.feature.cbt.data.remote.dto.ExamMicrophoneStateDto
import com.android.feature.cbt.data.remote.dto.ExamQuestionContentDto
import com.android.feature.cbt.data.remote.dto.ExamQuestionDto
import com.android.feature.cbt.data.remote.dto.ExamQuestionOptionDto
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAnswerGrading
import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
import com.android.feature.cbt.domain.model.ExamAttemptDetail
import com.android.feature.cbt.domain.model.ExamAttemptStart
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamAttemptSubmitResult
import com.android.feature.cbt.domain.model.ExamAttemptSummary
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.model.ExamOption
import com.android.feature.cbt.domain.model.ExamQuestion
import com.android.feature.cbt.domain.model.ExamQuestionType
import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

object ExamMappers {

    fun toDomainList(items: List<ExamMeItemDto>?): List<Exam> =
        items.orEmpty().mapNotNull { it.toDomainOrNull() }

    /** Drops rows without a parseable id or title — everything downstream can assume both exist. */
    private fun ExamMeItemDto.toDomainOrNull(): Exam? {
        val examId = id ?: return null
        return Exam(
            id = examId,
            title = title?.takeIf { it.isNotBlank() } ?: "(Tanpa judul)",
            subjectName = subject?.name?.takeIf { it.isNotBlank() } ?: "-",
            ownerName = owner?.name?.takeIf { it.isNotBlank() } ?: "-",
            displayStatus = parseDisplayStatus(displayStatus),
            isScheduled = isScheduled ?: false,
            openAt = parseDateTime(openAt),
            dueAt = parseDateTime(dueAt),
            durationMinutes = durationMinutes,
            questionCount = questionCount ?: 0,
            showResults = showResults ?: false,
            attempt = attempt?.toDomainOrNull(),
        )
    }

    /** Drops a response missing its id/examId/status — nothing downstream can act on it anyway. */
    fun toAttemptStartOrNull(dto: ExamAttemptDto): ExamAttemptStart? {
        val attemptId = dto.id ?: return null
        val examId = dto.examId ?: return null
        val status = parseAttemptStatus(dto.status) ?: return null
        return ExamAttemptStart(
            attemptId = attemptId,
            examId = examId,
            status = status,
            startedAt = parseDateTime(dto.startedAt),
            deadline = parseDateTime(dto.deadline),
        )
    }

    /** Drops a response missing its id/title — nothing downstream can render without them. */
    fun toExamDetailOrNull(dto: ExamDetailDto): ExamDetail? {
        val examId = dto.id ?: return null
        return ExamDetail(
            id = examId,
            title = dto.title?.takeIf { it.isNotBlank() } ?: "(Tanpa judul)",
            subjectName = dto.subject?.name?.takeIf { it.isNotBlank() } ?: "-",
            ownerName = dto.owner?.name?.takeIf { it.isNotBlank() } ?: "-",
            displayStatus = parseDisplayStatus(dto.displayStatus),
            description = dto.description?.takeIf { it.isNotBlank() },
            isScheduled = dto.isScheduled ?: false,
            openAt = parseDateTime(dto.openAt),
            dueAt = parseDateTime(dto.dueAt),
            durationMinutes = dto.durationMinutes,
            questionCount = dto.questionCount ?: 0,
            questionLimit = dto.questionLimit,
            passingScore = dto.passingScore,
            showResults = dto.showResults ?: false,
            showPoints = dto.showPoints ?: false,
            requiresPasscode = dto.requiresPasscode ?: false,
            cameraMode = parseCameraMode(dto.cameraMode),
            requireLocation = dto.requireLocation ?: false,
            enforceIntegrity = dto.enforceIntegrity ?: false,
            appSwitchLimit = dto.appSwitchLimit ?: 0,
        )
    }

    /** Drops a response missing its id/examId/status, or any question missing its id/type/text. */
    fun toAttemptDetailOrNull(dto: ExamAttemptDetailDto): ExamAttemptDetail? {
        val attemptId = dto.id ?: return null
        val examId = dto.examId ?: return null
        val status = parseAttemptStatus(dto.status) ?: return null

        val questions = dto.questions.orEmpty().mapNotNull { it.toDomainOrNull() }
        val questionsById = questions.associateBy { it.id }

        val answers = dto.answers.orEmpty().mapNotNull { answerDto ->
            val questionId = answerDto.examQuestionId ?: return@mapNotNull null
            val question = questionsById[questionId] ?: return@mapNotNull null
            val response = mapAnswerResponse(question.type, answerDto.response) ?: return@mapNotNull null
            questionId to response
        }.toMap()

        // Grading (AND-54): kept in its own map, keyed the same way as [answers], so the runner's
        // existing edit-state usage of `answers` is untouched by a field it never reads.
        val answerGrading = dto.answers.orEmpty().mapNotNull { answerDto ->
            val questionId = answerDto.examQuestionId ?: return@mapNotNull null
            questionId to ExamAnswerGrading(
                isCorrect = answerDto.isCorrect,
                earnedPoints = answerDto.earnedPoints,
                feedback = answerDto.feedback?.takeIf { it.isNotBlank() },
            )
        }.toMap()

        return ExamAttemptDetail(
            attemptId = attemptId,
            examId = examId,
            status = status,
            deadline = parseDateTime(dto.deadline),
            questions = questions,
            answers = answers,
            answerGrading = answerGrading,
            totalScore = dto.totalScore,
            appSwitchCount = dto.appSwitchCount ?: 0,
        )
    }

    /** Drops a question missing its id, an unrecognized [ExamQuestionDto.type], or blank text. */
    private fun ExamQuestionDto.toDomainOrNull(): ExamQuestion? {
        val questionId = id ?: return null
        val questionType = ExamQuestionType.entries.find { it.name == type } ?: return null
        val questionText = text?.takeIf { it.isNotBlank() } ?: return null
        val content = content ?: ExamQuestionContentDto()

        return ExamQuestion(
            id = questionId,
            order = order ?: 0,
            type = questionType,
            text = questionText,
            options = content.options.toOptionList(),
            matchingLeft = content.left.toOptionList(),
            matchingRight = content.right.toOptionList(),
            orderingItems = content.items.toOptionList(),
            blankIds = content.blanks.orEmpty().mapNotNull { it.id },
            numericUnit = content.unit?.takeIf { it.isNotBlank() },
            points = points,
        )
    }

    private fun List<ExamQuestionOptionDto>?.toOptionList(): List<ExamOption> =
        orEmpty().mapNotNull { dto ->
            val optionId = dto.id ?: return@mapNotNull null
            val optionText = dto.text ?: return@mapNotNull null
            ExamOption(id = optionId, text = optionText)
        }

    /**
     * Interprets [dto] against [type] since the JSON field a response lives in ("selected", "value")
     * is shared by more than one type — only the paired question's type disambiguates it (see
     * ExamAnswerResponseDto). Returns null when [dto] itself is null (no saved answer yet).
     */
    private fun mapAnswerResponse(type: ExamQuestionType, dto: ExamAnswerResponseDto?): ExamAnswerResponse? {
        if (dto == null) return null
        return when (type) {
            ExamQuestionType.MULTIPLE_CHOICE -> ExamAnswerResponse.SingleChoice(
                selectedOptionId = dto.selected?.takeIf { it.isJsonPrimitive }?.asString,
            )

            ExamQuestionType.MULTIPLE_ANSWER -> ExamAnswerResponse.MultipleChoice(
                selectedOptionIds = dto.selected?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { it.takeIf { element -> element.isJsonPrimitive }?.asString }
                    ?.toSet() ?: emptySet(),
            )

            ExamQuestionType.TRUE_FALSE -> ExamAnswerResponse.TrueFalseAnswer(
                value = dto.value?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean,
            )

            ExamQuestionType.SHORT_ANSWER -> ExamAnswerResponse.ShortAnswer(text = dto.text.orEmpty())

            ExamQuestionType.MATCHING -> ExamAnswerResponse.Matching(
                pairs = dto.pairs.orEmpty().mapNotNull { pair ->
                    val leftId = pair.leftId ?: return@mapNotNull null
                    val rightId = pair.rightId ?: return@mapNotNull null
                    leftId to rightId
                }.toMap(),
            )

            ExamQuestionType.ORDERING -> ExamAnswerResponse.Ordering(order = dto.order.orEmpty())

            ExamQuestionType.FILL_BLANK -> ExamAnswerResponse.FillBlank(
                blanks = dto.blanks.orEmpty().mapNotNull { blank ->
                    val blankId = blank.id ?: return@mapNotNull null
                    blankId to blank.text.orEmpty()
                }.toMap(),
            )

            ExamQuestionType.NUMERIC -> ExamAnswerResponse.Numeric(
                value = dto.value?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble,
            )

            ExamQuestionType.ESSAY -> ExamAnswerResponse.Essay(text = dto.text.orEmpty())
        }
    }

    /**
     * Reverse of [mapAnswerResponse]: serializes a domain answer back to the wire shape for
     * `PATCH /exam-attempts/{attemptId}` (AND-50). The sealed subtype alone determines which field
     * is populated, so unlike the read direction this needs no [ExamQuestionType] to disambiguate.
     */
    fun toAnswerRequestDto(response: ExamAnswerResponse): ExamAnswerResponseDto = when (response) {
        is ExamAnswerResponse.SingleChoice -> ExamAnswerResponseDto(
            selected = response.selectedOptionId?.let { JsonPrimitive(it) },
        )

        is ExamAnswerResponse.MultipleChoice -> ExamAnswerResponseDto(
            selected = JsonArray().apply { response.selectedOptionIds.forEach { add(it) } },
        )

        is ExamAnswerResponse.TrueFalseAnswer -> ExamAnswerResponseDto(
            value = response.value?.let { JsonPrimitive(it) },
        )

        is ExamAnswerResponse.ShortAnswer -> ExamAnswerResponseDto(text = response.text)

        is ExamAnswerResponse.Matching -> ExamAnswerResponseDto(
            pairs = response.pairs.map { (leftId, rightId) -> ExamMatchPairDto(leftId = leftId, rightId = rightId) },
        )

        is ExamAnswerResponse.Ordering -> ExamAnswerResponseDto(order = response.order)

        is ExamAnswerResponse.FillBlank -> ExamAnswerResponseDto(
            blanks = response.blanks.map { (id, text) -> ExamBlankAnswerDto(id = id, text = text) },
        )

        is ExamAnswerResponse.Numeric -> ExamAnswerResponseDto(
            value = response.value?.let { JsonPrimitive(it) },
        )

        is ExamAnswerResponse.Essay -> ExamAnswerResponseDto(text = response.text)
    }

    /** Drops a submit response missing its id/status — nothing downstream can act on it anyway. */
    fun toSubmitResultOrNull(dto: ExamAttemptDetailDto): ExamAttemptSubmitResult? {
        val attemptId = dto.id ?: return null
        val status = parseAttemptStatus(dto.status) ?: return null
        return ExamAttemptSubmitResult(attemptId = attemptId, status = status)
    }

    /** Drops a response missing its count — nothing downstream (warn-or-lock) can act on it anyway. */
    fun toAppSwitchResultOrNull(dto: ExamAppSwitchResultDto): ExamAppSwitchResult? {
        val count = dto.appSwitchCount ?: return null
        return ExamAppSwitchResult(
            appSwitchCount = count,
            remainingWarnings = dto.remainingWarnings ?: 0,
            locked = dto.locked ?: false,
        )
    }

    /** Default false (muted) on a missing field — the safer default is to not record. */
    fun toMicrophoneUnmuted(dto: ExamMicrophoneStateDto): Boolean = dto.unmuted ?: false

    private fun ExamAttemptSummaryDto.toDomainOrNull(): ExamAttemptSummary? {
        val attemptId = id ?: return null
        val attemptStatus = parseAttemptStatus(status) ?: return null
        return ExamAttemptSummary(
            id = attemptId,
            status = attemptStatus,
            submittedAt = parseDateTime(submittedAt),
            totalScore = totalScore,
        )
    }

    private fun parseDisplayStatus(raw: String?): ExamDisplayStatus =
        ExamDisplayStatus.entries.find { it.name == raw } ?: ExamDisplayStatus.FINISHED

    private fun parseAttemptStatus(raw: String?): ExamAttemptStatus? =
        ExamAttemptStatus.entries.find { it.name == raw }

    private fun parseCameraMode(raw: String?): ExamCameraMode =
        ExamCameraMode.entries.find { it.name == raw } ?: ExamCameraMode.OFF

    /**
     * Accepts an ISO date-time with offset/zone (`2026-07-21T08:00:00Z` / `+07:00`) — converted to
     * the device's local time — or a plain local date-time; returns null on anything unparseable.
     */
    private fun parseDateTime(raw: String?): LocalDateTime? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < 16) return null
        return try {
            OffsetDateTime.parse(trimmed).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(trimmed.take(19))
            } catch (_: Exception) {
                null
            }
        }
    }
}
