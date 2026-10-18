package com.android.feature.profile.ui.main

data class ProfileUiState(
    val isLoading: Boolean = false,
    val isLoggingOut: Boolean = false,
    val showLogoutDialog: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    /** "NISN 1234 · Siswa" — see [com.android.feature.profile.ui.components.identityLine]. */
    val identityLine: String = "",
    val userProfileImage: String? = null,
    val error: String? = null,
    /**
     * Literal `submit:attendance`, like the Beranda tile: `manage:attendance` and `manage:all` do not
     * owe attendance (KB SG-A-12, Pelaku), so they get no "Riwayat Presensi" row either.
     */
    val canSubmitAttendance: Boolean = false
)

sealed interface ProfileEffect {
    data object NavigateToAttendanceHistory : ProfileEffect
    data object NavigateToEditProfile : ProfileEffect
    data object NavigateToLetterList : ProfileEffect
    data object NavigateToPrivacyPolicy : ProfileEffect
    data object NavigateToTermsConditions : ProfileEffect
    data object NavigateToSettings : ProfileEffect
    data object NavigateToChangePassword : ProfileEffect
    data object NavigateToAccountSecurity : ProfileEffect
    data object NavigateToLogin : ProfileEffect
    data class ShowToast(val message: String) : ProfileEffect
}
