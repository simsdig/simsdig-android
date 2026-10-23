package com.android.feature.auth.ui.school

data class SchoolSelectionUiState(
    val schools: List<SchoolUiModel> = emptyList(),
    val selectedSchool: SchoolUiModel? = null,
    val isLoadingSchools: Boolean = false,
    val schoolsError: String? = null,
    val showSchoolListSheet: Boolean = false,
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = ""
)

sealed interface SchoolSelectionEffect {
    data object NavigateToHome : SchoolSelectionEffect

    /** The ViewModel cannot launch it: the Intent needs the screen's Activity, and the tab must land in that task so the returning App Link clears it. */
    data class OpenSignInPage(val url: String) : SchoolSelectionEffect
}
