package com.android.feature.lms.ui.coursedetail

import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizStatus
import com.android.feature.lms.domain.model.Topic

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
    val headerError: String? = null,
    val selectedTab: CourseTab = CourseTab.OVERVIEW,
    val topics: TabData<Topic> = TabData(),
    val materials: TabData<Material> = TabData(),
    val assignments: TabData<Assignment> = TabData(),
    val quizzes: TabData<Quiz> = TabData(),
) {
    // Drafts are hidden here, not in buildClassworkSections: the teacher screen shares it and must show them.
    private val visibleQuizzes: List<Quiz>
        get() = quizzes.items.filter { it.status != QuizStatus.DRAFT }

    val classworkSections: List<ClassworkSection>
        get() = buildClassworkSections(topics.items, materials.items, assignments.items, visibleQuizzes)

    // Null until loaded, so the stat shows "–" rather than a misleading 0.
    val quizzesCount: Int?
        get() = quizzes.takeIf { it.loaded }?.let { visibleQuizzes.size }

    val isClassworkLoading: Boolean
        get() = (topics.isLoading && !topics.loaded) ||
            (materials.isLoading && !materials.loaded) ||
            (assignments.isLoading && !assignments.loaded) ||
            (quizzes.isLoading && !quizzes.loaded)

    val classworkError: String?
        get() = if (classworkSections.isEmpty()) {
            topics.error ?: materials.error ?: assignments.error ?: quizzes.error
        } else {
            null
        }
}

sealed interface CourseDetailEffect {
    data class NavigateToMaterial(val materialId: String) : CourseDetailEffect
    data class NavigateToAssignment(val assignmentId: String) : CourseDetailEffect
    data class NavigateToQuiz(val quizId: String) : CourseDetailEffect
    data object NavigateBack : CourseDetailEffect
}
