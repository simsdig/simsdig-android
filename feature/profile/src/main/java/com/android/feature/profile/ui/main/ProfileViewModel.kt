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

    /** Follows the permission list, so a grant revoked on the web takes the row with it. */
    private fun observeAbility() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(canSubmitAttendance = ability.canExactly(AccessCatalog.submitAttendance)) }
            }
        }
    }

    /**
     * Same reason as home's observer: the edit form writes the new photo's URL after its upload
     * returns, which can be after this screen has already read it. Sole writer of
     * `userProfileImage`.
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

    /** No notifications screen or API exists yet; the row is rendered per the design regardless. */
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
     * Signs out and returns to the picker, keeping the school this device signed into.
     *
     * The stored `school_base_url` is deliberately left behind (SG-4): the picker preselects the
     * school it names, so the next person to use this phone does not have to find it in the list
     * again. It is an address, not a credential — [SchoolProvider] is cleared here and every
     * request is rewritten from disk only after someone signs in again.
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

    /**
     * Fills the NISN/NIP subtitle from the user API.
     *
     * Deliberately separate from the cached-session read above: the header is already on screen by
     * now, so a failure here leaves it intact and just drops the subtitle rather than replacing the
     * whole screen with an error.
     */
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
