package com.android.feature.lms.data.remote.dto

import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.data.dto.QuestionDto
import com.google.gson.annotations.SerializedName

/** `quiz` schema — the same shape for the course list and the single-quiz GET. */
data class QuizDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("courseId") val courseId: String? = null,
    @SerializedName("topicId") val topicId: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("openAt") val openAt: String? = null,
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("isLocked") val isLocked: Boolean? = null,
    @SerializedName("durationMinutes") val durationMinutes: Int? = null,
    @SerializedName("maxAttempts") val maxAttempts: Int? = null,
    @SerializedName("showResults") val showResults: Boolean? = null,
    @SerializedName("showPoints") val showPoints: Boolean? = null,
    @SerializedName("passingScore") val passingScore: Int? = null,
    @SerializedName("order") val order: Int? = null,
    @SerializedName("questionCount") val questionCount: Int? = null,
    @SerializedName("totalPoints") val totalPoints: Int? = null,
    // Student-only: null for staff callers, which is why this is not defaulted to 0 downstream.
    @SerializedName("myAttemptCount") val myAttemptCount: Int? = null,
    @SerializedName("myLastAttempt") val myLastAttempt: QuizLastAttemptDto? = null,
    // Strict mode (SG-245). `passcode` itself is staff-only and never read here.
    @SerializedName("requiresPasscode") val requiresPasscode: Boolean? = null,
    @SerializedName("enforceIntegrity") val enforceIntegrity: Boolean? = null,
    @SerializedName("appSwitchLimit") val appSwitchLimit: Int? = null,
    @SerializedName("isStrict") val isStrict: Boolean? = null,
)

data class QuizLastAttemptDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("totalScore") val totalScore: Int? = null,
)

/** `quiz-attempt` schema — one row of the attempt history. */
data class QuizAttemptDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("quizId") val quizId: String? = null,
    @SerializedName("attemptNumber") val attemptNumber: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
    @SerializedName("totalScore") val totalScore: Int? = null,
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
)

/**
 * `quiz-attempt-detail` — a flattened `quiz-attempt` plus the parent quiz slice, the questions to
 * answer and the answers saved so far. Question/response payloads are the app-wide shared ones in
 * :core:question; quizzes and exams speak the same Question JSON contract (CR-422).
 */
data class QuizAttemptDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("quizId") val quizId: String? = null,
    @SerializedName("attemptNumber") val attemptNumber: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
    @SerializedName("totalScore") val totalScore: Int? = null,
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
    @SerializedName("quiz") val quiz: QuizAttemptQuizDto? = null,
    @SerializedName("questions") val questions: List<QuestionDto>? = null,
    @SerializedName("answers") val answers: List<QuizAnswerDto>? = null,
)

data class QuizAttemptQuizDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("durationMinutes") val durationMinutes: Int? = null,
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("showResults") val showResults: Boolean? = null,
    @SerializedName("showPoints") val showPoints: Boolean? = null,
    @SerializedName("passingScore") val passingScore: Int? = null,
    @SerializedName("totalPoints") val totalPoints: Int? = null,
    @SerializedName("enforceIntegrity") val enforceIntegrity: Boolean? = null,
    @SerializedName("appSwitchLimit") val appSwitchLimit: Int? = null,
)

/**
 * Optional body of `POST /quizzes/{quizId}/attempts` (SG-245). [surface] is always sent: a strict
 * quiz refuses a start that names none, and a loose one ignores it. [passcode] is left out when null
 * (the shared Gson has no `serializeNulls`), which is what a quiz without a code expects.
 */
data class QuizStartRequestDto(
    @SerializedName("surface") val surface: String = SURFACE_MOBILE,
    @SerializedName("passcode") val passcode: String? = null,
) {
    companion object {
        const val SURFACE_MOBILE = "MOBILE"
    }
}

/**
 * `quiz-answer` schema. [isCorrect]/[earnedPoints]/[feedback] stay null for a student until the
 * attempt is GRADED and the quiz's `showResults` is enabled — the server withholds them itself,
 * this DTO just carries whatever it sends.
 */
data class QuizAnswerDto(
    @SerializedName("quizQuestionId") val quizQuestionId: String? = null,
    @SerializedName("response") val response: AnswerResponseDto? = null,
    @SerializedName("isFlagged") val isFlagged: Boolean? = null,
    @SerializedName("isCorrect") val isCorrect: Boolean? = null,
    @SerializedName("earnedPoints") val earnedPoints: Int? = null,
    @SerializedName("feedback") val feedback: String? = null,
)

/**
 * Body for `PATCH /quiz-attempts/{attemptId}` (autosave). Answers are upserted per
 * [QuizAnswerSaveDto.quizQuestionId] — send only what changed since the last save; omitted questions
 * are left untouched server-side. `isFlagged` is always sent so clearing a mark actually persists
 * (omitting it means "leave the stored flag unchanged").
 */
data class QuizAutosaveRequestDto(
    @SerializedName("answers") val answers: List<QuizAnswerSaveDto>,
)

data class QuizAnswerSaveDto(
    @SerializedName("quizQuestionId") val quizQuestionId: String,
    @SerializedName("response") val response: AnswerResponseDto,
    @SerializedName("isFlagged") val isFlagged: Boolean,
)
