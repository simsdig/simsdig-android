package com.android.feature.lms.ui.courses

import com.android.feature.lms.domain.model.Course

data class CoursesUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val courses: List<Course> = emptyList(),
    val error: String? = null,
    val query: String = "",
    val subjectFilter: String? = null,
) {
    /** Distinct non-blank subjects for the filter chips. */
    val subjects: List<String>
        get() = courses.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted()

    /** Courses after applying the search query and subject filter — what the list actually renders. */
    val filteredCourses: List<Course>
        get() {
            val q = query.trim()
            return courses.filter { course ->
                val matchesSubject = subjectFilter == null || course.subject.equals(subjectFilter, ignoreCase = true)
                val matchesQuery = q.isBlank() || listOf(
                    course.name, course.subject, course.className, course.teacherName,
                ).any { it.contains(q, ignoreCase = true) }
                matchesSubject && matchesQuery
            }
        }

    val isEmpty: Boolean get() = !isLoading && error == null && courses.isEmpty()

    /** There are courses, but the current search/filter matches none. */
    val isNoResult: Boolean get() = !isLoading && error == null && courses.isNotEmpty() && filteredCourses.isEmpty()
}

/**
 * One-off UI effects (navigation/toast) — replayed once, never part of state.
 * User intents are plain public functions on [CoursesViewModel], not a sealed Event.
 */
sealed interface CoursesEffect {
    data class NavigateToCourse(val courseId: String) : CoursesEffect
    data class ShowToast(val message: String) : CoursesEffect
}
