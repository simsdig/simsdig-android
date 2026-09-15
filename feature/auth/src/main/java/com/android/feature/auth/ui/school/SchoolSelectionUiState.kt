package com.android.feature.auth.ui.school

/**
 * SchoolSelectionUiState + one-off SchoolSelectionEffect for the app's login entry: pick a school,
 * then sign in through the system browser (SG-4). Intents are public functions on
 * [SchoolSelectionViewModel] (MVVM) — no Event/onEvent.
 *
 * The list itself is loaded over the network (SG-4), so it has its own two fields:
 * [isLoadingSchools] and [schoolsError] belong to the picker, while [isLoading] and [errorMessage]
 * belong to the sign-in that follows. A failed list is not a failed sign-in, and the user is
 * offered a retry inside the sheet.
 *
 * [errorMessage] is the one line under the button (SG-95). Everything the screen has to say lands
 * there - a refused sign-in, a device with no browser, the reason a session redirect gave - and it
 * stays until the next attempt replaces or clears it. There is no toast and no effect for it.
 */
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

    /**
     * Open [url] in the system browser. The ViewModel cannot do it itself — launching an Intent
     * needs the Activity the screen is composed in, and the tab has to land in that same task so
     * the App Link coming back clears it off the top.
     */
    data class OpenSignInPage(val url: String) : SchoolSelectionEffect
}
