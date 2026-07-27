package com.android.feature.cbt.ui.examrunner

import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.model.ExamQuestion
import com.android.feature.cbt.domain.model.isAnswered
import java.time.LocalDateTime

data class ExamRunnerUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val examId: String = "",
    val attemptId: String = "",
    /** Server-shuffled order for this attempt — never re-sorted client-side. */
    val questions: List<ExamQuestion> = emptyList(),
    /** Keyed by [ExamQuestion.id]; local-only until AND-50 wires up autosave. */
    val answers: Map<String, ExamAnswerResponse> = emptyMap(),
    val currentIndex: Int = 0,
    /** Counts down to this. Null (once loaded) means the exam is unscheduled — no time limit. */
    val deadline: LocalDateTime? = null,
    val remainingSeconds: Long? = null,
    /** [remainingSeconds] the instant the countdown first ticked — the denominator for the timer ring. */
    val totalSeconds: Long? = null,
    val isTimeUp: Boolean = false,
    /** True when the loaded attempt wasn't IN_PROGRESS to begin with (e.g. already LOCKED elsewhere). */
    val isReadOnly: Boolean = false,
    /** True once the student has confirmed "Selesai Ujian" — the actual submit call is AND-50's job. */
    val isSubmitted: Boolean = false,
) {
    val currentQuestion: ExamQuestion? get() = questions.getOrNull(currentIndex)
    val isUnscheduled: Boolean get() = !isLoading && error == null && deadline == null
    /** Answering is blocked because time ran out, the attempt was already closed, or it was just submitted. */
    val isLocked: Boolean get() = isTimeUp || isReadOnly || isSubmitted
    val answeredCount: Int get() = questions.count { answers[it.id]?.isAnswered(it) == true }
    val unansweredCount: Int get() = questions.size - answeredCount
    /** Fraction of time left, for the countdown ring. Null when unscheduled or not yet ticked once. */
    val timerFraction: Float? get() {
        val total = totalSeconds ?: return null
        val remaining = remainingSeconds ?: return null
        if (total <= 0) return null
        return (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}
