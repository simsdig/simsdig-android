package com.android.feature.auth.ui.school

/**
 * SchoolSelectionUiState + one-off SchoolSelectionEffect for the production login entry (pick a
 * school, then log in via WebView bottom sheet). Intents are public functions on
 * [SchoolSelectionViewModel] (MVVM) — no Event/onEvent.
 */
data class SchoolSelectionUiState(
    val schools: List<SchoolUiModel> = emptyList(),
    val selectedSchool: SchoolUiModel? = null,
    val showSchoolListSheet: Boolean = false,
    val showLoginSheet: Boolean = false,
    val loginSheetOpenedAtElapsedMs: Long? = null,
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = ""
)

sealed interface SchoolSelectionEffect {
    data object NavigateToHome : SchoolSelectionEffect
    data class ShowError(val message: String) : SchoolSelectionEffect
}
