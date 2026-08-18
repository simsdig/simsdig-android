package com.android.feature.lms.ui.coursedetail

import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizStatus
import com.android.feature.lms.domain.model.Topic

/** iOS parity: Ringkasan (overview) + Pembelajaran (Materi+Tugas merged per topic) — no Forum tab. */
enum class CourseTab(val label: String) {
    OVERVIEW("Ringkasan"),
    CLASSWORK("Pembelajaran"),
}

data class TabData<T>(
    val isLoading: Boolean = false,
    val items: List<T> = emptyList(),
    val error: String? = null,
    val loaded: Boolean = false,
)

data class CourseDetailUiState(
    val isLoadingHeader: Boolean = false,
    val isRefreshing: Boolean = false,
    val course: CourseDetail? = null,
    val selectedTab: CourseTab = CourseTab.OVERVIEW,
    val topics: TabData<Topic> = TabData(),
    val materials: TabData<Material> = TabData(),
    val assignments: TabData<Assignment> = TabData(),
    val quizzes: TabData<Quiz> = TabData(),
) {
    /**
     * Quizzes a student may actually open. A DRAFT is the teacher's unfinished work: the server still
     * lists it, but it has no start button ([QuizDetailUiState.canStart] wants PUBLISHED), so showing
     * it only offers a dead end. Filtered here rather than inside [buildClassworkSections], which the
     * teacher screen shares and which must keep drafts visible.
     */
    private val visibleQuizzes: List<Quiz>
        get() = quizzes.items.filter { it.status != QuizStatus.DRAFT }

    /** Materi + Tugas + Kuis merged into topic-grouped sections — the Pembelajaran tab's content. */
    val classworkSections: List<ClassworkSection>
        get() = buildClassworkSections(topics.items, materials.items, assignments.items, visibleQuizzes)

    /**
     * The Ringkasan "Kuis" stat, counted off the same list Pembelajaran renders so the two tabs cannot
     * disagree. Null until the list has arrived, so the column shows "–" like Materi and Tugas instead
     * of a 0 that would read as "this course has no quiz".
     */
    val quizzesCount: Int?
        get() = quizzes.takeIf { it.loaded }?.let { visibleQuizzes.size }

    /** Pembelajaran needs all four lists, so it isn't ready until none is still on its first load. */
    val isClassworkLoading: Boolean
        get() = (topics.isLoading && !topics.loaded) ||
            (materials.isLoading && !materials.loaded) ||
            (assignments.isLoading && !assignments.loaded) ||
            (quizzes.isLoading && !quizzes.loaded)

    /** Surfaced only when there is nothing to show; a partial merge beats an error page. */
    val classworkError: String?
        get() = if (classworkSections.isEmpty()) {
            topics.error ?: materials.error ?: assignments.error ?: quizzes.error
        } else {
            null
        }
}

/**
 * One-off UI effects (navigation) — replayed once, never part of state.
 * User intents are plain public functions on [CourseDetailViewModel], not a sealed Event.
 */
sealed interface CourseDetailEffect {
    data class NavigateToMaterial(val materialId: String) : CourseDetailEffect
    data class NavigateToAssignment(val assignmentId: String) : CourseDetailEffect
    data class NavigateToQuiz(val quizId: String) : CourseDetailEffect
    data object NavigateBack : CourseDetailEffect
}
