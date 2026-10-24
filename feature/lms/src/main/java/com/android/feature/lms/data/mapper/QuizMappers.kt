package com.android.feature.lms.data.mapper

import com.android.core.question.data.QuestionMappers
import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.data.remote.dto.QuizAttemptDetailDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDto
import com.android.feature.lms.data.remote.dto.QuizAttemptQuizDto
import com.android.feature.lms.data.remote.dto.QuizDto
import com.android.feature.lms.data.remote.dto.QuizGroupDto
import com.android.feature.lms.data.remote.dto.QuizLastAttemptDto
import com.android.feature.lms.domain.model.GroupMember
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptQuizRef
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.QuizGroup
import com.android.feature.lms.domain.model.QuizLastAttempt
import com.android.feature.lms.domain.model.QuizStatus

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
        // An older server sends none of the strict fields: the quiz is loose.
        requiresPasscode = requiresPasscode ?: false,
        enforceIntegrity = enforceIntegrity ?: false,
        appSwitchLimit = appSwitchLimit ?: 0,
        isStrict = isStrict ?: false,
        groupSetName = groupSet?.let { it.name.orEmpty() },
        myGroup = myGroup?.toDomain(),
        usedAttemptCount = usedAttemptCount,
    )
}

private fun QuizLastAttemptDto.toDomainOrNull(): QuizLastAttempt? {
    val attemptId = id ?: return null
    return QuizLastAttempt(
        id = attemptId,
        status = QuizAttemptStatus.fromString(status),
        totalScore = totalScore,
        startedByName = startedBy?.name?.takeIf { it.isNotBlank() },
    )
}

private fun QuizGroupDto.toDomain(): QuizGroup = QuizGroup(
    id = id.orEmpty(),
    name = name.orEmpty(),
    members = members.orEmpty().map { GroupMember(id = it.id.orEmpty(), name = it.name.orEmpty(), imageUrl = "") },
)

// An unknown status stays UNKNOWN, not dropped: the server counts the row toward the attempt limit.
fun QuizAttemptDto.toDomainOrNull(): QuizAttemptSummary? {
    val attemptId = id ?: return null
    return QuizAttemptSummary(
        id = attemptId,
        quizId = quizId.orEmpty(),
        attemptNumber = attemptNumber ?: 0,
        status = QuizAttemptStatus.fromString(status),
        startedAt = startedAt,
        submittedAt = submittedAt,
        totalScore = totalScore,
        appSwitchCount = appSwitchCount ?: 0,
        startedByName = startedBy?.name?.takeIf { it.isNotBlank() },
        // A backend before SG-251 lists only the caller's own attempts.
        isOwn = isOwn ?: true,
    )
}

// The quiz slice carries the deadline and reveal flags, so an attempt without it is dropped.
// UNKNOWN status is shown as finished rather than failing to open.
fun QuizAttemptDetailDto.toDomainOrNull(): QuizAttemptDetail? {
    val attemptId = id ?: return null
    val attemptStatus = QuizAttemptStatus.fromString(status)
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
        appSwitchCount = appSwitchCount ?: 0,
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
        enforceIntegrity = enforceIntegrity ?: false,
        appSwitchLimit = appSwitchLimit ?: 0,
    )
}
