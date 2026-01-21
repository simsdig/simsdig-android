package com.android.coreapp.ui.screen.login

/**
 * LoginContract
 *
 * Definisi interaksi (State, Event, Effect) untuk halaman Login.
 */

// 1. STATE
data class LoginUiState(
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false, // Masih disimpan sebagai state flag jika dibutuhkan oleh UI
    val errorMessage: String? = null,
    val sessionToken: String? = null,
    val sessionData: String? = null,
    val userName: String? = null,
    val userEmail: String? = null,
    val userProfile: String? = null
)

// 2. EVENT
sealed interface LoginEvent {
    data class OnSessionReceived(val token: String, val sessionData: String?) : LoginEvent
    data object ClearError : LoginEvent
}

// 3. EFFECT
sealed interface LoginEffect {
    data object NavigateToHome : LoginEffect
    data class ShowError(val message: String) : LoginEffect
}
