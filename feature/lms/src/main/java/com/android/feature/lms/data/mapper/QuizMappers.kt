package com.android.feature.lms.data.mapper

import com.android.core.question.data.QuestionMappers
import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.data.remote.dto.QuizAttemptDetailDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDto
import com.android.feature.lms.data.remote.dto.QuizAttemptQuizDto
import com.android.feature.lms.data.remote.dto.QuizDto
import com.android.feature.lms.data.remote.dto.QuizLastAttemptDto
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptQuizRef
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.QuizLastAttempt
import com.android.feature.lms.domain.model.QuizStatus

/** Wire → domain for the quiz endpoints. All server nullability is absorbed here. */

/** Drops a quiz without a parseable id — nothing downstream can open or render it. */
fun QuizDto.toDomainOrNull(): Quiz? {
    val quizId = id ?: return null
    return Quiz(
        id = quizId,
        courseId = courseId.orEmpty(),
        topicId = topicId,
        title = title?.takeIf { it.isNotBlank() } ?: "(Tanpa judul)",
        descriptionHtml = description?.takeIf { it.isNotBlank() },
        status = QuizStatus.fromString(status),
        openAt = openAt,
        dueAt = dueAt,
        isLocked = isLocked ?: false,
        durationMinutes = durationMinutes,
        // Server default is 1; a missing value must not read as "unlimited".
        maxAttempts = maxAttempts ?: 1,
        showResults = showResults ?: false,
        showPoints = showPoints ?: true,
        passingScore = passingScore,
        order = order ?: 0,
        questionCount = questionCount ?: 0,
        totalPoints = totalPoints ?: 0,
        myAttemptCount = myAttemptCount,
        myLastAttempt = myLastAttempt?.toDomainOrNull(),
    )
}

private fun QuizLastAttemptDto.toDomainOrNull(): QuizLastAttempt? {
    val attemptId = id ?: return null
    val attemptStatus = QuizAttemptStatus.fromStringOrNull(status) ?: return null
    return QuizLastAttempt(id = attemptId, status = attemptStatus, totalScore = totalScore)
}

/** Drops an attempt row missing its id or an unrecognized status — neither is renderable. */
fun QuizAttemptDto.toDomainOrNull(): QuizAttemptSummary? {
    val attemptId = id ?: return null
    val attemptStatus = QuizAttemptStatus.fromStringOrNull(status) ?: return null
    return QuizAttemptSummary(
        id = attemptId,
        quizId = quizId.orEmpty(),
        attemptNumber = attemptNumber ?: 0,
        status = attemptStatus,
        startedAt = startedAt,
        submittedAt = submittedAt,
        totalScore = totalScore,
    )
}

/**
 * Drops an attempt missing its id, status or parent-quiz slice — the taking screen needs all three
 * (the quiz slice carries the deadline and the reveal flags). Questions missing id/type/text are
 * dropped individually by [QuestionMappers]; answers for a dropped question are dropped with it.
 */
fun QuizAttemptDetailDto.toDomainOrNull(): QuizAttemptDetail? {
    val attemptId = id ?: return null
    val attemptStatus = QuizAttemptStatus.fromStringOrNull(status) ?: return null
    val quizRef = quiz?.toDomainOrNull() ?: return null

    val questions = questions.orEmpty().mapNotNull(QuestionMappers::toQuestionOrNull)
    val questionsById = questions.associateBy { it.id }

    val answers = mutableMapOf<String, AnswerResponse>()
    val flagged = mutableSetOf<String>()
    val grading = mutableMapOf<String, AnswerGrading>()

    answers@ for (answer in this.answers.orEmpty()) {
        val questionId = answer.quizQuestionId ?: continue@answers
        val question = questionsById[questionId] ?: continue@answers
        QuestionMappers.toAnswerResponse(question.type, answer.response)?.let { answers[questionId] = it }
        if (answer.isFlagged == true) flagged += questionId
        val entry = AnswerGrading(
            isCorrect = answer.isCorrect,
            earnedPoints = answer.earnedPoints,
            feedback = answer.feedback?.takeIf { it.isNotBlank() },
        )
        if (entry.hasAnything) grading[questionId] = entry
    }

    return QuizAttemptDetail(
        id = attemptId,
        quizId = quizId.orEmpty(),
        attemptNumber = attemptNumber ?: 0,
        status = attemptStatus,
        startedAt = startedAt,
        submittedAt = submittedAt,
        totalScore = totalScore,
        quiz = quizRef,
        questions = questions,
        answers = answers,
        flagged = flagged,
        grading = grading,
    )
}

private fun QuizAttemptQuizDto.toDomainOrNull(): QuizAttemptQuizRef? {
    val quizId = id ?: return null
    return QuizAttemptQuizRef(
        id = quizId,
        title = title?.takeIf { it.isNotBlank() } ?: "(Tanpa judul)",
        durationMinutes = durationMinutes,
        dueAt = dueAt,
        showResults = showResults ?: false,
        showPoints = showPoints ?: true,
        passingScore = passingScore,
        totalPoints = totalPoints ?: 0,
    )
}
