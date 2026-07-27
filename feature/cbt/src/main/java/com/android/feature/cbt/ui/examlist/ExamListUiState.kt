package com.android.feature.cbt.ui.examlist

import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.ui.components.ExamListSection
import com.android.feature.cbt.ui.components.listSection

data class ExamListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val exams: List<Exam> = emptyList(),
    val error: String? = null,
) {
    /** No data to show (and nothing loading / no error) -> empty state. */
    val isEmpty: Boolean get() = !isLoading && error == null && exams.isEmpty()

    /** Error with nothing already on screen -> full error state (otherwise a toast is enough). */
    val showError: Boolean get() = !isLoading && error != null && exams.isEmpty()

    /** Roster split into triage buckets, action-needed first; empty buckets are dropped. Order within a bucket is preserved from the API. */
    internal val groupedExams: List<Pair<ExamListSection, List<Exam>>>
        get() = ExamListSection.entries
            .map { section -> section to exams.filter { it.listSection() == section } }
            .filter { it.second.isNotEmpty() }
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ExamListEffect {
    data class ShowToast(val message: String) : ExamListEffect
    data class NavigateToRoute(val route: String) : ExamListEffect
}
