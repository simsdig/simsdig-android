package com.android.coreapp.ui.screen.school

// State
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

// Event
sealed interface SchoolSelectionEvent {
    data object OnOpenSchoolList : SchoolSelectionEvent
    data object OnCloseSchoolList : SchoolSelectionEvent
    data class OnSchoolSelected(val school: SchoolUiModel) : SchoolSelectionEvent
    data class OnSearchQueryChanged(val query: String) : SchoolSelectionEvent
    data object OnContinueClicked : SchoolSelectionEvent
    data object OnLoginDismissed : SchoolSelectionEvent
    data class OnTokenReceived(val token: String) : SchoolSelectionEvent
    data object ClearError : SchoolSelectionEvent
}

// Effect
sealed interface SchoolSelectionEffect {
    data object NavigateToHome : SchoolSelectionEffect
    data class ShowError(val message: String) : SchoolSelectionEffect
}
