package com.android.feature.classroster.ui.list

import com.android.feature.classroster.domain.model.SchoolClass

data class ClassRosterListUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val classes: List<SchoolClass> = emptyList(),
    val query: String = "",
    val academicYears: List<String> = emptyList(),
    val selectedAcademicYear: String? = null,
    val error: String? = null,
) {
    val isEmpty: Boolean get() = !loading && error == null && classes.isEmpty()
    val showError: Boolean get() = !loading && error != null && classes.isEmpty()
}

sealed interface ClassRosterListEffect {
    data class NavigateToDetail(val classId: String) : ClassRosterListEffect
    data class ShowToast(val message: String) : ClassRosterListEffect
}
