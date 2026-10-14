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
    /** Surfaced under the attempt list; never replaces attempts that are already on screen. */
    val attemptsError: String? = null,
    val attemptsLoaded: Boolean = false,
    /** False for staff: the attempt list endpoint answers with the whole roster, not a personal
     *  history, so the "Percobaan Saya" section is student-only (same gate as web/iOS). */
    val isStudent: Boolean = true,
    /** The access-code dialog of a strict quiz (SG-253), open before a fresh start only. */
    val passcodePromptVisible: Boolean = false,
    val passcode: String = "",
    /** True while the start that carries [passcode] is in flight. */
    val isStarting: Boolean = false,
    /** Shown under the code field: a blank code, or the server's refusal of a wrong one. */
    val startError: String? = null,
) {
    val inProgressAttempt: QuizAttemptSummary?
        get() = attempts.firstOrNull { it.status == QuizAttemptStatus.IN_PROGRESS }

    val limitReached: Boolean
        get() = quiz != null && attempts.size >= quiz.maxAttempts

    val pastDue: Boolean
        get() = quiz?.dueAt?.let { isPast(it) } == true

    /**
     * Startable only from a settled list, mirroring the web/iOS `canStart` gate: PUBLISHED, no open
     * attempt, limit not reached, deadline not passed. A not-yet-open quiz is deliberately left to
     * the server to reject on start — `isLocked` is a snapshot from load time, and a client clock is
     * not the authority on whether the window has opened.
     */
    val canStart: Boolean
        get() = isStudent &&
            attemptsLoaded &&
            attemptsError == null &&
            quiz?.status == QuizStatus.PUBLISHED &&
            inProgressAttempt == null &&
            !limitReached &&
            !pastDue

    /**
     * The "Kuis Ketat" rules a student should know before starting (SG-253), one line each. Empty
     * for a loose quiz, which shows no card at all.
     */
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

    /** At most one notice — the most relevant wins (open/closed state lives on the status chip). */
    val statusNotice: String?
        get() = when {
            !isStudent -> null
            limitReached -> "Batas percobaan telah tercapai"
            pastDue && inProgressAttempt == null -> "Tenggat kuis telah berakhir"
            else -> null
        }
}

sealed interface QuizDetailEffect {
    /** Start or resume — the screen never decides which; the repository does. */
    data class NavigateToTaking(val quizId: String) : QuizDetailEffect
    data class NavigateToAttemptResult(val attemptId: String) : QuizDetailEffect
    data object NavigateBack : QuizDetailEffect
}

/** True when [iso] is in the past. Unparseable input reads as "not past" — never block on a guess. */
internal fun isPast(iso: String): Boolean = parseInstantOrNull(iso)?.isBefore(ZonedDateTime.now()) == true

internal fun parseInstantOrNull(iso: String): ZonedDateTime? = try {
    OffsetDateTime.parse(iso).toZonedDateTime()
} catch (_: Exception) {
    null
}
