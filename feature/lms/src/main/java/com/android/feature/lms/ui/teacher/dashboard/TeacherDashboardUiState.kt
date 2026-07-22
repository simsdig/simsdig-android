package com.android.feature.lms.ui.teacher.dashboard

import com.android.feature.lms.domain.model.TeacherDashboard

data class TeacherDashboardUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val dashboard: TeacherDashboard? = null,
    val error: String? = null,
)

sealed interface TeacherDashboardEffect {
    data class NavigateToCourse(val courseId: String) : TeacherDashboardEffect
    data class ShowToast(val message: String) : TeacherDashboardEffect
}
