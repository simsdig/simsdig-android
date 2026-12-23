package com.android.feature.lms.domain.model

import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question

enum class QuizStatus {
    DRAFT, PUBLISHED, CLOSED;

    companion object {
        fun fromString(value: String?): QuizStatus = when (value?.uppercase()) {
            "PUBLISHED" -> PUBLISHED
            "CLOSED" -> CLOSED
            else -> DRAFT
        }
    }
}

// LOCKED: a strict quiz hit `appSwitchLimit` (SG-245); scored like a submit, a teacher can reopen it.
// UNKNOWN keeps a row with a status this build lacks on screen, so "Mulai" does not come back.
enum class QuizAttemptStatus {
    IN_PROGRESS, SUBMITTED, GRADED, LOCKED, UNKNOWN;

    val isHandedIn: Boolean get() = this == SUBMITTED || this == GRADED || this == LOCKED

    companion object {
        fun fromString(value: String?): QuizAttemptStatus =
            entries.find { it != UNKNOWN && it.name == value?.uppercase() } ?: UNKNOWN
    }
}

data class QuizLastAttempt(
    val id: String,
    val status: QuizAttemptStatus,
    val totalScore: Int?,
    /** Who started a group attempt and alone may continue it; null on an individual one. */
    val startedById: String? = null,
    val startedByName: String? = null,
) {
    // Unknown on either side reads as the caller's: before SG-251 every attempt was, and a wrong
    // guess only costs the server's refusal, never a blocked start.
    fun isStartedBy(userId: String?): Boolean = startedById == null || userId == null || startedById == userId
}

// [myAttemptCount] / [myLastAttempt] are student-only: null for staff, so not defaulted.
data class Quiz(
    val id: String,
    val courseId: String,
    val topicId: String?,
    val title: String,
    val descriptionHtml: String?,
    val status: QuizStatus,
    val openAt: String?,
    val dueAt: String?,
    val isLocked: Boolean,
    val durationMinutes: Int?,
    val maxAttempts: Int,
    val showResults: Boolean,
    val showPoints: Boolean,
    val passingScore: Int?,
    val order: Int,
    val questionCount: Int,
    val totalPoints: Int,
    val myAttemptCount: Int?,
    val myLastAttempt: QuizLastAttempt?,
    val requiresPasscode: Boolean = false,
    val enforceIntegrity: Boolean = false,
    val appSwitchLimit: Int = 0,
    /** A strict quiz refuses a start that names no `surface` (SG-245). */
    val isStrict: Boolean = false,
    /** "Satu perangkat per siswa": an attempt is bound to the phone that starts it (SG-724). */
    val singleDevice: Boolean = false,
    /** "Izinkan lewat browser": off, Core refuses a browser start, never the app's (SG-727). */
    val allowBrowser: Boolean = true,
    /** "Wajib lokasi": Core refuses a start without a position (SG-725). */
    val requireLocation: Boolean = false,
    /** Null on an individual quiz. */
    val groupSetName: String? = null,
    /** The caller's group in the set; null when they are in none and take the quiz alone. */
    val myGroup: CourseGroup? = null,
    /** What the next start counts against [maxAttempts]; null for staff and on a backend before SG-251. */
    val usedAttemptCount: Int? = null,
) {
    val isGroupQuiz: Boolean
        get() = groupSetName != null

    val refusesFakeLocation: Boolean get() = enforceIntegrity && requireLocation
}

data class QuizAttemptSummary(
    val id: String,
    val quizId: String,
    val attemptNumber: Int,
    val status: QuizAttemptStatus,
    val startedAt: String?,
    val submittedAt: String?,
    /** Normalized 0-100; null until graded or while results are withheld. */
    val totalScore: Int?,
    val appSwitchCount: Int = 0,
    /** Set on a group attempt only. */
    val startedByName: String? = null,
    /** False for a teammate's group attempt, which only its starter may continue. */
    val isOwn: Boolean = true,
) {
    // A LOCKED score stays hidden: a teacher's reset clears it and the student resumes that attempt.
    val visibleScore: Int? get() = totalScore.takeIf { status != QuizAttemptStatus.LOCKED }
}

data class QuizAttemptQuizRef(
    val id: String,
    val title: String,
    val durationMinutes: Int?,
    val dueAt: String?,
    val showResults: Boolean,
    val showPoints: Boolean,
    val passingScore: Int?,
    val totalPoints: Int,
    val enforceIntegrity: Boolean = false,
    val appSwitchLimit: Int = 0,
    val singleDevice: Boolean = false,
    val requireLocation: Boolean = false,
) {
    val refusesFakeLocation: Boolean get() = enforceIntegrity && requireLocation
}

// [questions] are server-shuffled per attempt: never re-sort by [Question.order].
// [answers]/[flagged]/[grading] are keyed by [Question.id], not the answer's own id.
data class QuizAttemptDetail(
    val id: String,
    val quizId: String,
    val attemptNumber: Int,
    val status: QuizAttemptStatus,
    val startedAt: String?,
    val submittedAt: String?,
    val totalScore: Int?,
    val quiz: QuizAttemptQuizRef,
    val questions: List<Question>,
    val answers: Map<String, AnswerResponse>,
    val flagged: Set<String>,
    val grading: Map<String, AnswerGrading>,
    val appSwitchCount: Int = 0,
)
