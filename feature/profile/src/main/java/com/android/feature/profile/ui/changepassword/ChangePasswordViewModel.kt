package com.android.feature.profile.ui.changepassword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.AuthTokenProvider
import com.android.core.common.Resource
import com.android.core.common.session.ChangePasswordUseCase
import com.android.core.common.session.SessionRepository
import com.android.feature.profile.ui.changepassword.ChangePasswordUiState.Companion.MIN_PASSWORD_LENGTH
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChangePasswordViewModel(
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChangePasswordUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ChangePasswordEffect>()
    val effect = _effect.receiveAsFlow()

    fun onCurrentPasswordChange(value: String) {
        _uiState.update { it.copy(currentPassword = value) }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                newPassword = value,
                newPasswordError = validateNewPassword(value),
                // Re-check the confirm field against the new value so a previously-matching pair
                // becomes an error live (and vice versa).
                confirmPasswordError = validateConfirm(value, it.confirmPassword)
            )
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                confirmPasswordError = validateConfirm(it.newPassword, value)
            )
        }
    }

    fun onToggleRevokeOtherSessions(value: Boolean) {
        _uiState.update { it.copy(revokeOtherSessions = value) }
    }

    fun onToggleCurrentVisibility() {
        _uiState.update { it.copy(showCurrentPassword = !it.showCurrentPassword) }
    }

    fun onToggleNewVisibility() {
        _uiState.update { it.copy(showNewPassword = !it.showNewPassword) }
    }

    fun onToggleConfirmVisibility() {
        _uiState.update { it.copy(showConfirmPassword = !it.showConfirmPassword) }
    }

    fun onSubmit() {
        val state = _uiState.value
        val newError = validateNewPassword(state.newPassword)
        val confirmError = validateConfirm(state.newPassword, state.confirmPassword)
        if (state.currentPassword.isBlank() || newError != null || confirmError != null) {
            _uiState.update { it.copy(newPasswordError = newError, confirmPasswordError = confirmError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }

            val result = changePasswordUseCase(
                currentPassword = state.currentPassword,
                newPassword = state.newPassword,
                revokeOtherSessions = state.revokeOtherSessions
            )

            _uiState.update { it.copy(isSubmitting = false) }

            when (result) {
                is Resource.Success -> {
                    // Persist the rotated token (if any) to BOTH the in-memory cache and DataStore so
                    // AuthInterceptor uses the new token immediately and the session survives a revoke.
                    result.data?.let { newToken ->
                        sessionRepository.saveToken(newToken)
                        AuthTokenProvider.setToken(newToken)
                    }
                    _effect.trySend(ChangePasswordEffect.Success)
                }

                is Resource.Error ->
                    _effect.trySend(ChangePasswordEffect.ShowError(result.message ?: GENERIC_ERROR))

                else -> Unit
            }
        }
    }

    private fun validateNewPassword(value: String): String? =
        if (value.isNotEmpty() && value.length < MIN_PASSWORD_LENGTH) MIN_LENGTH_ERROR else null

    private fun validateConfirm(newPassword: String, confirm: String): String? =
        if (confirm.isNotEmpty() && confirm != newPassword) MISMATCH_ERROR else null

    private companion object {
        const val MIN_LENGTH_ERROR = "Minimal 8 karakter"
        const val MISMATCH_ERROR = "Konfirmasi kata sandi tidak cocok"
        const val GENERIC_ERROR = "Gagal mengganti kata sandi"
    }
}
