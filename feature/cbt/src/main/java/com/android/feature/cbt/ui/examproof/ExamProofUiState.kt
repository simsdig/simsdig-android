package com.android.feature.cbt.ui.examproof

import com.android.feature.cbt.domain.model.ExamAttemptStatus
import java.time.LocalDateTime

data class ExamProofUiState(
    val attemptLoading: Boolean = true,
    val examLoading: Boolean = true,
    val attemptError: String? = null,
    val examError: String? = null,
    val attemptUnreachable: Boolean = false,
    val attemptId: String = "",
    val status: ExamAttemptStatus? = null,
    val examTitle: String? = null,
    val studentName: String? = null,
    val nisn: String? = null,
    val startedAt: LocalDateTime? = null,
    val submittedAt: LocalDateTime? = null,
    val answeredCount: Int = 0,
    val questionCount: Int = 0,
) {
    /** A locked attempt is handed to "Ujian Terkunci" instead, so it waits behind the spinner. */
    val lockedOut: Boolean get() = status == ExamAttemptStatus.LOCKED

    val isLoading: Boolean get() = ((attemptLoading || examLoading) && error == null) || lockedOut

    /** Only the attempt can fail the proof: the exam detail gives the title alone, shown as "-" without it. */
    val error: String? get() = attemptError

    private val loaded: Boolean get() = status != null && !examLoading

    /** Only a handed-in attempt has anything to prove. */
    val proofAvailable: Boolean
        get() = loaded && (status == ExamAttemptStatus.SUBMITTED || status == ExamAttemptStatus.GRADED)

    val proofUnavailable: Boolean get() = loaded && !proofAvailable && !lockedOut

    val proofCode: String get() = proofCodeOf(attemptId)
}

/** Last 8 characters of the attempt id as XXXX-XXXX; a shorter id is shown whole. */
internal fun proofCodeOf(attemptId: String): String {
    val tail = attemptId.takeLast(8).uppercase()
    return if (tail.length < 8) tail else "${tail.take(4)}-${tail.drop(4)}"
}
