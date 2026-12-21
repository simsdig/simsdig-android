package com.android.feature.violation.ui.points

import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsFilter

/** The student screen sets this on the ranking's back stack entry after a reduction; the ranking reads it once and resets it. */
const val VIOLATION_POINTS_REFRESH_KEY = "violation_points_refresh"

data class ViolationPointsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val students: List<StudentPoints> = emptyList(),
    val searchQuery: String = "",
    val classId: String? = null,
    val atLimitOnly: Boolean = false,
    /** Empty when the account cannot read the rombel list (`read:class`) or it failed: the filter is then not offered. */
    val classes: List<ClassOption> = emptyList(),
    val error: String? = null,
    val page: Int = 0,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
    val pagesLanded: Int = 0
) {
    val filter: StudentPointsFilter
        get() {
            val raw = StudentPointsFilter(search = searchQuery, classId = classId, atLimitOnly = atLimitOnly)
            return raw.copy(search = raw.effectiveSearch)
        }

    val selectedClassName: String?
        get() = classes.firstOrNull { it.id == classId }?.label

    val showsClassFilter: Boolean
        get() = classes.isNotEmpty()

    val isFiltering: Boolean
        get() = filter.let { it.search != null || it.classId != null || it.atLimitOnly }

    val isBusy: Boolean
        get() = isLoading || isLoadingMore || isRefreshing

    val showsFullScreenError: Boolean
        get() = error != null && students.isEmpty() && !isLoading

    val emptyDescription: String
        get() = if (isFiltering) "Tidak ada siswa yang sesuai dengan filter ini." else "Belum ada data siswa."
}

sealed interface ViolationPointsEffect {
    data class ShowToast(val message: String) : ViolationPointsEffect
    data class NavigateToStudent(val studentId: String) : ViolationPointsEffect
    data object NavigateBack : ViolationPointsEffect
}
