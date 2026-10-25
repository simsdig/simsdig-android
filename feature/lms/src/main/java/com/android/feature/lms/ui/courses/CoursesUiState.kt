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

    val isNoResult: Boolean get() = !isLoading && error == null && courses.isNotEmpty() && filteredCourses.isEmpty()
}

enum class CourseSort {
    NONE,
    NAME,
    PROGRESS,
}

sealed interface CoursesEffect {
    data class NavigateToCourse(val courseId: String) : CoursesEffect
    data class ShowToast(val message: String) : CoursesEffect
}
