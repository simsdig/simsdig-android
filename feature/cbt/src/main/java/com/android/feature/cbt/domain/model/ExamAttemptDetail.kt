package com.android.feature.cbt.domain.model

import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import java.time.LocalDateTime

data class ExamAttemptDetail(
    val attemptId: String,
    val examId: String,
    val status: ExamAttemptStatus,
    val deadline: LocalDateTime?,
    val questions: List<Question>,
    val answers: Map<String, AnswerResponse>,
    val answerGrading: Map<String, AnswerGrading> = emptyMap(),
    val totalScore: Int? = null,
    val appSwitchCount: Int,
    val participantName: String? = null,
    val participantNisn: String? = null,
    val startedAt: LocalDateTime? = null,
    val submittedAt: LocalDateTime? = null,
)
