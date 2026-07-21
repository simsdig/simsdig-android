package com.android.feature.lms.ui.courses

import com.android.feature.lms.domain.model.Course

data class CoursesUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val courses: List<Course> = emptyList(),
    val error: String? = null,
    val query: String = "",
    val sort: CourseSort = CourseSort.NONE,
) {
    /** Courses after applying the search query and [sort] — what the list actually renders. */
    val filteredCourses: List<Course>
        get() {
            val q = query.trim()
            val filtered = courses.filter { course ->
                q.isBlank() || listOf(
                    course.name, course.subject, course.className, course.teacherName,
                ).any { it.contains(q, ignoreCase = true) }
            }
            return when (sort) {
                CourseSort.NONE -> filtered
                CourseSort.NAME -> filtered.sortedBy { it.subject.ifBlank { it.name }.lowercase() }
                CourseSort.PROGRESS -> filtered.sortedByDescending {
                    if (it.progressTotal > 0) it.progressCompleted.toFloat() / it.progressTotal else -1f
                }
            }
        }

    val isEmpty: Boolean get() = !isLoading && error == null && courses.isEmpty()

    /** There are courses, but the current search/filter matches none. */
    val isNoResult: Boolean get() = !isLoading && error == null && courses.isNotEmpty() && filteredCourses.isEmpty()
}

/** Sort criteria for the class grid, picked from the sort button next to the search bar. */
enum class CourseSort {
    NONE,
    NAME,
    PROGRESS,
}

/**
 * One-off UI effects (navigation/toast) — replayed once, never part of state.
 * User intents are plain public functions on [CoursesViewModel], not a sealed Event.
 */
sealed interface CoursesEffect {
    data class NavigateToCourse(val courseId: String) : CoursesEffect
    data class ShowToast(val message: String) : CoursesEffect
}
