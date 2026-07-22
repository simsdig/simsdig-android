package com.android.feature.lms.ui.teacher.courses

import com.android.feature.lms.domain.model.TeacherCourse

data class TeacherCoursesUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val courses: List<TeacherCourse> = emptyList(),
    val error: String? = null,
    val query: String = "",
) {
    val filteredCourses: List<TeacherCourse>
        get() {
            val q = query.trim()
            if (q.isBlank()) return courses
            return courses.filter { course ->
                listOf(course.title, course.subjectName, course.className, course.ownerName)
                    .any { it.contains(q, ignoreCase = true) }
            }
        }

    val isEmpty: Boolean get() = !isLoading && error == null && courses.isEmpty()

    val isNoResult: Boolean get() = !isLoading && error == null && courses.isNotEmpty() && filteredCourses.isEmpty()
}

sealed interface TeacherCoursesEffect {
    data class NavigateToCourse(val courseId: String) : TeacherCoursesEffect
    data object NavigateToDashboard : TeacherCoursesEffect
    data class ShowToast(val message: String) : TeacherCoursesEffect
}
