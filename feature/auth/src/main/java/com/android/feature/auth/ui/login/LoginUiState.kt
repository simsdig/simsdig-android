package com.android.feature.auth.ui.login

/**
 * LoginUiState + one-off LoginEffect for the WebView-based login screen (development flavor).
 * Intents are public functions on [LoginViewModel] (MVVM) — no Event/onEvent.
 */
data class LoginUiState(
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val errorMessage: String? = null,
    val sessionToken: String? = null,
    val userName: String? = null,
    val userEmail: String? = null,
    val userProfile: String? = null
)

sealed interface LoginEffect {
    data object NavigateToHome : LoginEffect
    data class ShowError(val message: String) : LoginEffect
}
