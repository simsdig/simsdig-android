package com.android.feature.profile.ui.changepassword

data class ChangePasswordUiState(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val showCurrentPassword: Boolean = false,
    val showNewPassword: Boolean = false,
    val showConfirmPassword: Boolean = false,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val isSubmitting: Boolean = false
) {
    /** Submit is enabled only when all three fields are valid and no request is in flight. */
    val canSubmit: Boolean
        get() = currentPassword.isNotBlank() &&
            newPassword.length >= MIN_PASSWORD_LENGTH &&
            confirmPassword == newPassword &&
            newPasswordError == null &&
            confirmPasswordError == null &&
            !isSubmitting

    companion object {
        const val MIN_PASSWORD_LENGTH = 8
    }
}

sealed interface ChangePasswordEffect {
    data class ShowError(val message: String) : ChangePasswordEffect
    data object Success : ChangePasswordEffect
}
