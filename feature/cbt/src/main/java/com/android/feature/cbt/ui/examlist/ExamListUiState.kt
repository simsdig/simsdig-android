package com.android.feature.cbt.ui.examlist

import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.ui.components.ExamListSection
import com.android.feature.cbt.ui.components.listSection
import java.time.LocalDateTime

data class ExamListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val exams: List<Exam> = emptyList(),
    val error: String? = null,
    /** Free-text search over title, mata pelajaran and pengajar. Filtered in memory — the roster is
     *  one student's exams, never a page big enough to be worth a query parameter. */
    val query: String = "",
) {
    /** No data to show (and nothing loading / no error) -> empty state. */
    val isEmpty: Boolean get() = !isLoading && error == null && exams.isEmpty()

    /** Error with nothing already on screen -> full error state (otherwise a toast is enough). */
    val showError: Boolean get() = !isLoading && error != null && exams.isEmpty()

    /** The roster has exams, but the search hides all of them — a different dead end than
     *  [isEmpty], and one the student can fix themselves. */
    val showNoMatches: Boolean
        get() = !isLoading && error == null && exams.isNotEmpty() && groupedExams.isEmpty()

    /**
     * Roster split into triage buckets, action-needed first; empty buckets are dropped.
     *
     * Within a bucket the order is by the clock rather than the API's, because that is the question
     * each bucket answers: what closes soonest, what opens next, what was handed in most recently.
     */
    internal val groupedExams: List<Pair<ExamListSection, List<Exam>>>
        get() = ExamListSection.entries
            .map { section -> section to matching.filter { it.listSection() == section }.sortedFor(section) }
            .filter { it.second.isNotEmpty() }

    /** While searching, the hits are one short list: bucket headers over them would be scaffolding
     *  around two or three cards. */
    internal val showSectionHeaders: Boolean get() = query.isBlank()

    private val matching: List<Exam>
        get() = if (query.isBlank()) exams else exams.filter { it.matches(query.trim()) }
}

private fun Exam.matches(query: String): Boolean =
    title.contains(query, ignoreCase = true) ||
        subjectName.contains(query, ignoreCase = true) ||
        ownerName.contains(query, ignoreCase = true)

/** MIN/MAX stand in for a missing date so unscheduled exams sort to the end either direction. */
private fun List<Exam>.sortedFor(section: ExamListSection): List<Exam> = when (section) {
    ExamListSection.ACTION_NEEDED -> sortedBy { it.dueAt ?: LocalDateTime.MAX }
    ExamListSection.SCHEDULED -> sortedBy { it.openAt ?: LocalDateTime.MAX }
    ExamListSection.DONE -> sortedByDescending { it.attempt?.submittedAt ?: it.dueAt ?: LocalDateTime.MIN }
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ExamListEffect {
    data class ShowToast(val message: String) : ExamListEffect
    data class NavigateToRoute(val route: String) : ExamListEffect
}
