package com.android.feature.lms.ui.quizdetail

import com.android.core.assessment.location.LocationAccess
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
    // 404 for a student: scheduled or gone (SG-353). Not a failure to retry.
    val isUnavailable: Boolean = false,
    val attempts: List<QuizAttemptSummary> = emptyList(),
    val attemptsError: String? = null,
    val attemptsLoaded: Boolean = false,
    // False for staff: the attempt list endpoint answers with the whole roster, not a personal history.
    val isStudent: Boolean = true,
    val passcodePromptVisible: Boolean = false,
    val passcode: String = "",
    val isStarting: Boolean = false,
    val startError: String? = null,
    val currentUserId: String? = null,
    // The screen reads it before the quiz arrives; until then nothing may start.
    val locationAccess: LocationAccess = LocationAccess.PERMISSION_MISSING,
    val locationFix: LocationFix = LocationFix.NONE,
) {
    // Own only: a teammate's live group attempt is theirs alone to continue (SG-251).
    val inProgressAttempt: QuizAttemptSummary?
        get() = attempts.firstOrNull { it.status == QuizAttemptStatus.IN_PROGRESS && it.isOwn }

    // While a teammate works the group's attempt nobody else in the group may start one. The list and
    // `myLastAttempt` come from two reads, so either one showing it is enough.
    private val teammateStarterName: String?
        get() {
            val listed = attempts.firstOrNull { it.status == QuizAttemptStatus.IN_PROGRESS && !it.isOwn }
            val last = quiz?.myLastAttempt
                ?.takeIf { it.status == QuizAttemptStatus.IN_PROGRESS && !it.isStartedBy(currentUserId) }
            if (listed == null && last == null) return null
            return listed?.startedByName ?: last?.startedByName ?: "anggota kelompokmu"
        }

    private val teammateWorking: Boolean
        get() = teammateStarterName != null

    // `usedAttemptCount` is the group's count on a group quiz, where the list holds only what is
    // credited to the student. The larger of the two survives a reload where only one read succeeds.
    val limitReached: Boolean
        get() = quiz != null && maxOf(quiz.usedAttemptCount ?: 0, attempts.size) >= quiz.maxAttempts

    private val inGroup: Boolean
        get() = quiz?.myGroup != null

    val showsGroupSection: Boolean
        get() = isStudent && quiz?.isGroupQuiz == true

    val showsAppOnlyHint: Boolean
        get() = quiz?.allowBrowser == false

    val attemptsTitle: String
        get() = if (inGroup) "Percobaan Kelompok" else "Percobaan Saya"

    val attemptCountFact: Pair<String, Int>?
        get() {
            val quiz = quiz?.takeIf { isStudent } ?: return null
            if (inGroup) return quiz.usedAttemptCount?.let { "Percobaan kelompok" to it }
            val count = if (attemptsLoaded) attempts.size else quiz.myAttemptCount
            return count?.let { "Percobaan saya" to it }
        }

    // A student who joined after the group's attempts were submitted is credited none of them.
    val emptyAttemptsText: String
        get() = when {
            !inGroup -> "Kamu belum mengerjakan kuis ini."
            (quiz?.usedAttemptCount ?: 0) > 0 -> "Percobaan kelompokmu dibuat sebelum kamu bergabung."
            else -> "Kelompokmu belum mengerjakan kuis ini."
        }

    val teammateNotice: String?
        get() = teammateStarterName?.let { "Sedang dikerjakan oleh $it" }

    val pastDue: Boolean
        get() = quiz?.dueAt?.let { isPast(it) } == true

    // A not-yet-open quiz is left to the server to reject: `isLocked` is a load-time snapshot and a
    // client clock is not the authority on the window.
    val canStart: Boolean
        get() = isStudent &&
            !isUnavailable &&
            attemptsLoaded &&
            attemptsError == null &&
            quiz?.status == QuizStatus.PUBLISHED &&
            inProgressAttempt == null &&
            !teammateWorking &&
            !limitReached &&
            !pastDue

    /** Asked for only when the student can start or continue right now (SG-733). */
    val asksLocation: Boolean
        get() = quiz?.requireLocation == true && isStudent && (canStart || inProgressAttempt != null)

    /** Only a start waits for a position: Core never refuses a live attempt without one. */
    val startNeedsLocation: Boolean
        get() = quiz?.requireLocation == true && canStart

    val locationBlock: LocationAccess?
        get() = locationAccess.takeIf { startNeedsLocation && it != LocationAccess.READY }

    val looksForFix: Boolean
        get() = startNeedsLocation && locationAccess == LocationAccess.READY

    val startEnabled: Boolean
        get() = !startNeedsLocation || (locationBlock == null && locationFix == LocationFix.FOUND)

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
            // A live attempt is counted already: "all used" would read as finished while it runs.
            inProgressAttempt != null || teammateWorking -> null
            limitReached && inGroup -> "Kelompokmu sudah memakai semua percobaan"
            limitReached -> "Batas percobaan telah tercapai"
            pastDue -> "Tenggat kuis telah berakhir"
            else -> null
        }
}

/** The position a location-required quiz waits for before "Mulai". */
enum class LocationFix { NONE, SEARCHING, FOUND, FAILED, FAKE }

sealed interface QuizDetailEffect {
    /** Mulai only: the taking screen starts the attempt. */
    data class NavigateToTaking(val quizId: String) : QuizDetailEffect

    /** An attempt that exists, live or finished. Opening it can never start another. */
    data class NavigateToAttempt(val attemptId: String) : QuizDetailEffect
    data object NavigateBack : QuizDetailEffect
}

// Unparseable input reads as "not past": never block on a guess.
internal fun isPast(iso: String): Boolean = parseInstantOrNull(iso)?.isBefore(ZonedDateTime.now()) == true

internal fun parseInstantOrNull(iso: String): ZonedDateTime? = try {
    OffsetDateTime.parse(iso).toZonedDateTime()
} catch (_: Exception) {
    null
}
