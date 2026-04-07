package com.android.coreapp.ui.screen.profile.main

data class ProfileUiState(
    val isLoading: Boolean = false,
    val isLoggingOut: Boolean = false,
    val showLogoutDialog: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val userProfileImage: String? = null,
    val error: String? = null
)

sealed interface ProfileEvent {
    data object LoadProfile : ProfileEvent
    data object Refresh : ProfileEvent
    data object OnEditProfileClick : ProfileEvent
    data object OnAttendanceHistoryClick : ProfileEvent
    data object OnLetterListClick : ProfileEvent
    data object OnPrivacyPolicyClick : ProfileEvent
    data object OnTermsConditionsClick : ProfileEvent
    data object OnLogoutClick : ProfileEvent
    data object OnConfirmLogout : ProfileEvent
    data object OnDismissLogoutDialog : ProfileEvent
}

sealed interface ProfileEffect {
    data object NavigateToAttendanceHistory : ProfileEffect
    data object NavigateToEditProfile : ProfileEffect
    data object NavigateToLetterList : ProfileEffect
    data object NavigateToPrivacyPolicy : ProfileEffect
    data object NavigateToTermsConditions : ProfileEffect
    data object NavigateToLogin : ProfileEffect
    data class ShowToast(val message: String) : ProfileEffect
}
