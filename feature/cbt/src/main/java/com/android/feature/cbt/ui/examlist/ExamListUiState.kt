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
    val query: String = "",
) {
    val isEmpty: Boolean get() = !isLoading && error == null && exams.isEmpty()

    val showError: Boolean get() = !isLoading && error != null && exams.isEmpty()

    val showNoMatches: Boolean
        get() = !isLoading && error == null && exams.isNotEmpty() && groupedExams.isEmpty()

    internal val groupedExams: List<Pair<ExamListSection, List<Exam>>>
        get() = ExamListSection.entries
            .map { section -> section to matching.filter { it.listSection() == section }.sortedFor(section) }
            .filter { it.second.isNotEmpty() }

    internal val showSectionHeaders: Boolean get() = query.isBlank()

    private val matching: List<Exam>
        get() = if (query.isBlank()) exams else exams.filter { it.matches(query.trim()) }
}

private fun Exam.matches(query: String): Boolean =
    title.contains(query, ignoreCase = true) ||
        subjectName.contains(query, ignoreCase = true) ||
        ownerName.contains(query, ignoreCase = true)

private fun List<Exam>.sortedFor(section: ExamListSection): List<Exam> = when (section) {
    ExamListSection.ACTION_NEEDED -> sortedBy { it.dueAt ?: LocalDateTime.MAX }
    ExamListSection.SCHEDULED -> sortedBy { it.openAt ?: LocalDateTime.MAX }
    ExamListSection.DONE -> sortedByDescending { it.attempt?.submittedAt ?: it.dueAt ?: LocalDateTime.MIN }
}

sealed interface ExamListEffect {
    data class ShowToast(val message: String) : ExamListEffect
    data class NavigateToRoute(val route: String) : ExamListEffect
}
