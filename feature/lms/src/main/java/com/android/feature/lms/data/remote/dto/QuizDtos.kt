package com.android.feature.lms.data.remote.dto

import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.data.dto.QuestionDto
import com.google.gson.annotations.SerializedName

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
    // Student-only: null for staff, so not defaulted to 0 downstream.
    @SerializedName("myAttemptCount") val myAttemptCount: Int? = null,
    @SerializedName("myLastAttempt") val myLastAttempt: QuizLastAttemptDto? = null,
    @SerializedName("requiresPasscode") val requiresPasscode: Boolean? = null,
    @SerializedName("enforceIntegrity") val enforceIntegrity: Boolean? = null,
    @SerializedName("appSwitchLimit") val appSwitchLimit: Int? = null,
    @SerializedName("isStrict") val isStrict: Boolean? = null,
    // Null on an individual quiz, and absent on a backend from before SG-251.
    @SerializedName("groupSet") val groupSet: GroupSetDto? = null,
    // Null too for a member in no group of the set, who takes the quiz alone.
    @SerializedName("myGroup") val myGroup: QuizGroupDto? = null,
    // What the next start counts against `maxAttempts`: the group's attempts on a group quiz.
    @SerializedName("usedAttemptCount") val usedAttemptCount: Int? = null,
)

data class QuizLastAttemptDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("totalScore") val totalScore: Int? = null,
    @SerializedName("startedBy") val startedBy: QuizPersonDto? = null,
)

// An attempt's `group` carries no `members`; `myGroup` lists who is in it now.
data class QuizGroupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("members") val members: List<QuizPersonDto>? = null,
)

data class QuizPersonDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
)

data class QuizAttemptDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("quizId") val quizId: String? = null,
    @SerializedName("attemptNumber") val attemptNumber: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
    @SerializedName("totalScore") val totalScore: Int? = null,
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
    // Group attempt fields (SG-251): `userId` is the starter, so a listed attempt may be a teammate's.
    @SerializedName("group") val group: QuizGroupDto? = null,
    @SerializedName("startedBy") val startedBy: QuizPersonDto? = null,
    @SerializedName("creditedMembers") val creditedMembers: List<QuizPersonDto>? = null,
    @SerializedName("isOwn") val isOwn: Boolean? = null,
)

// Question/response payloads are the shared :core:question ones (CR-422).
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

// [surface] is always sent: a strict quiz refuses a start without it (SG-245).
// A null [passcode] is omitted by Gson, which is what a quiz without a code expects.
data class QuizStartRequestDto(
    @SerializedName("surface") val surface: String = SURFACE_MOBILE,
    @SerializedName("passcode") val passcode: String? = null,
) {
    companion object {
        const val SURFACE_MOBILE = "MOBILE"
    }
}

// [isCorrect]/[earnedPoints]/[feedback] are withheld by the server until GRADED and `showResults`.
data class QuizAnswerDto(
    @SerializedName("quizQuestionId") val quizQuestionId: String? = null,
    @SerializedName("response") val response: AnswerResponseDto? = null,
    @SerializedName("isFlagged") val isFlagged: Boolean? = null,
    @SerializedName("isCorrect") val isCorrect: Boolean? = null,
    @SerializedName("earnedPoints") val earnedPoints: Int? = null,
    @SerializedName("feedback") val feedback: String? = null,
)

// Answers are upserted per question; omitted ones stay untouched. `isFlagged` is always sent,
// since omitting it keeps the stored flag.
data class QuizAutosaveRequestDto(
    @SerializedName("answers") val answers: List<QuizAnswerSaveDto>,
)

data class QuizAnswerSaveDto(
    @SerializedName("quizQuestionId") val quizQuestionId: String,
    @SerializedName("response") val response: AnswerResponseDto,
    @SerializedName("isFlagged") val isFlagged: Boolean,
)
