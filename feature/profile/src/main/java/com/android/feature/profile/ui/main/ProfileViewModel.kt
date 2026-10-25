package com.android.feature.profile.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Constant
import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SignOutUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.profile.ui.components.identityLine
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val sessionRepository: SessionRepository,
    private val signOutUseCase: SignOutUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ProfileEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        observeUserProfile()
        observeAbility()
        loadCurrentUser()
    }

    private fun observeAbility() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(canSubmitAttendance = ability.canExactly(AccessCatalog.submitAttendance)) }
            }
        }
    }

    /**
     * The edit form writes the new photo URL after its upload returns, possibly after this screen read
     * it. Sole writer of `userProfileImage`.
     */
    private fun observeUserProfile() {
        viewModelScope.launch {
            sessionRepository.getUserProfileFlow().collect { path ->
                _uiState.update {
                    it.copy(userProfileImage = path?.let { stored -> Constant.getAssetUrl(stored) })
                }
            }
        }
    }

    fun refresh() = loadCurrentUser(forceRefresh = true)

    fun onSettingsClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToSettings) }
    }

    fun onEditProfileClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToEditProfile) }
    }

    fun onChangePasswordClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToChangePassword) }
    }

    fun onAccountSecurityClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToAccountSecurity) }
    }

    fun onNotificationClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.ShowToast(COMING_SOON)) }
    }

    fun onAttendanceHistoryClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToAttendanceHistory) }
    }

    fun onLetterListClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToLetterList) }
    }

    fun onPrivacyPolicyClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToPrivacyPolicy) }
    }

    fun onTermsConditionsClick() {
        viewModelScope.launch { _effect.trySend(ProfileEffect.NavigateToTermsConditions) }
    }

    fun onLogoutClick() {
        _uiState.update { it.copy(showLogoutDialog = true) }
    }

    fun onDismissLogoutDialog() {
        _uiState.update { it.copy(showLogoutDialog = false) }
    }

    fun onConfirmLogout() {
        _uiState.update { it.copy(showLogoutDialog = false) }
        performLogout()
    }

    /**
     * The stored `school_base_url` is deliberately left behind (SG-4): the picker preselects it. It is
     * an address, not a credential.
     */
    private fun performLogout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true) }
            try {
                signOutUseCase()

                sessionRepository.clearSession()
                SchoolProvider.setCurrentBaseUrl(null)

                _effect.trySend(ProfileEffect.NavigateToLogin)
            } catch (e: Exception) {
                sessionRepository.clearSession()
                SchoolProvider.setCurrentBaseUrl(null)
                _effect.trySend(ProfileEffect.NavigateToLogin)
                _effect.trySend(ProfileEffect.ShowToast("Logout selesai dengan peringatan: ${e.message}"))
            } finally {
                _uiState.update { it.copy(isLoggingOut = false) }
            }
        }
    }

    private fun loadCurrentUser(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val userName = sessionRepository.getCachedUserName() ?: ""
                val userEmail = sessionRepository.getCachedUserEmail() ?: ""

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userName = userName,
                        userEmail = userEmail,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Gagal memuat profil"
                    )
                }
                return@launch
            }

            loadIdentityLine(forceRefresh)
        }
    }

    /** Separate from the cached-session read: a failure here only drops the subtitle. */
    private suspend fun loadIdentityLine(forceRefresh: Boolean) {
        getCurrentUserUseCase(forceRefresh)
            .catch { /* keep the cached header; the subtitle stays empty */ }
            .collect { resource ->
                val currentUser = (resource as? Resource.Success)?.data ?: return@collect
                _uiState.update { it.copy(identityLine = identityLine(currentUser)) }
            }
    }

    private companion object {
        const val COMING_SOON = "Fitur Segera Hadir"
    }
}
