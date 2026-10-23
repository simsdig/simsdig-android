package com.android.feature.lms.ui.quizdetail

import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.QuizStatus
import java.time.OffsetDateTime
import java.time.ZonedDateTime

data class QuizDetailUiState(
    val isLoadingQuiz: Boolean = false,
    val isLoadingAttempts: Boolean = false,
    val isRefreshing: Boolean = false,
    val quiz: Quiz? = null,
    val quizError: String? = null,
    val attempts: List<QuizAttemptSummary> = emptyList(),
    val attemptsError: String? = null,
    val attemptsLoaded: Boolean = false,
    // False for staff: the attempt list endpoint answers with the whole roster, not a personal history.
    val isStudent: Boolean = true,
    val passcodePromptVisible: Boolean = false,
    val passcode: String = "",
    val isStarting: Boolean = false,
    val startError: String? = null,
) {
    val inProgressAttempt: QuizAttemptSummary?
        get() = attempts.firstOrNull { it.status == QuizAttemptStatus.IN_PROGRESS }

    val limitReached: Boolean
        get() = quiz != null && attempts.size >= quiz.maxAttempts

    val pastDue: Boolean
        get() = quiz?.dueAt?.let { isPast(it) } == true

    // A not-yet-open quiz is left to the server to reject: `isLocked` is a load-time snapshot and a
    // client clock is not the authority on the window.
    val canStart: Boolean
        get() = isStudent &&
            attemptsLoaded &&
            attemptsError == null &&
            quiz?.status == QuizStatus.PUBLISHED &&
            inProgressAttempt == null &&
            !limitReached &&
            !pastDue

    val strictRules: List<String>
        get() {
            val quiz = quiz?.takeIf { it.isStrict } ?: return emptyList()
            return buildList {
                if (quiz.requiresPasscode) add("Perlu kode akses dari guru untuk mulai")
                if (quiz.enforceIntegrity) {
                    add("Layar penuh dan tangkapan layar diblokir selama mengerjakan")
                    if (quiz.appSwitchLimit > 0) {
                        add("Kuis terkunci jika keluar dari aplikasi ${quiz.appSwitchLimit} kali")
                    }
                }
                add("Maksimal ${quiz.maxAttempts} kali percobaan")
            }
        }

    val statusNotice: String?
        get() = when {
            !isStudent -> null
            limitReached -> "Batas percobaan telah tercapai"
            pastDue && inProgressAttempt == null -> "Tenggat kuis telah berakhir"
            else -> null
        }
}

sealed interface QuizDetailEffect {
    data class NavigateToTaking(val quizId: String) : QuizDetailEffect
    data class NavigateToAttemptResult(val attemptId: String) : QuizDetailEffect
    data object NavigateBack : QuizDetailEffect
}

// Unparseable input reads as "not past": never block on a guess.
internal fun isPast(iso: String): Boolean = parseInstantOrNull(iso)?.isBefore(ZonedDateTime.now()) == true

internal fun parseInstantOrNull(iso: String): ZonedDateTime? = try {
    OffsetDateTime.parse(iso).toZonedDateTime()
} catch (_: Exception) {
    null
}
