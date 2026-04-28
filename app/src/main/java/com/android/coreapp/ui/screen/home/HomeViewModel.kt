package com.android.coreapp.ui.screen.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.ui.navigation.Screen
import com.android.domain.common.Constant
import com.android.domain.common.Resource
import com.android.domain.model.currentuser.UserType
import com.android.domain.repository.SessionRepository
import com.android.domain.usecase.auth.GetSessionUseCase
import com.android.domain.usecase.auth.SignOutUseCase
import com.android.domain.usecase.attendance.GetTodayAttendanceUseCase
import com.android.domain.usecase.attendance.GetAttendanceSummaryUseCase
import com.android.domain.usecase.settings.GetSchoolSettingsUseCase
import com.android.domain.usecase.user.GetCurrentUserUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val sessionRepository: SessionRepository,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTodayAttendanceUseCase: GetTodayAttendanceUseCase,
    private val getAttendanceSummaryUseCase: GetAttendanceSummaryUseCase,
    private val getSchoolSettingsUseCase: GetSchoolSettingsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<HomeEffect>()
    val effect = _effect.receiveAsFlow()

    private var lastAttendanceFetchTime: Long = 0L
    private var lastSummaryFetchTime: Long = 0L

    companion object {
        private const val TAG = "HomeViewModel"
        private const val ATTENDANCE_CACHE_DURATION_MS = 30_000L
    }

    init {
        loadUserData()
        syncSession()
        loadTodayAttendance()
        loadAttendanceSummary()
        loadSchoolSettings()
    }

    fun onResume() {
        val now = System.currentTimeMillis()
        if (now - lastAttendanceFetchTime > ATTENDANCE_CACHE_DURATION_MS) {
            loadTodayAttendance()
        }
        if (now - lastSummaryFetchTime > ATTENDANCE_CACHE_DURATION_MS) {
            loadAttendanceSummary()
        }
    }

    private fun syncSession() {
        viewModelScope.launch {
            val isSessionValid = validateSession()
            if (isSessionValid) {
                getDataCurrentUser()
            }
        }
    }

    private suspend fun validateSession(): Boolean {
        _uiState.update { it.copy(isLoading = true) }

        return try {
            when (val result = getSessionUseCase()) {
                is Resource.Success -> {
                    result.data?.user?.let { user ->
                        sessionRepository.saveSession(
                            token = sessionRepository.getToken() ?: "",
                            userId = user.id,
                            userName = user.name,
                            userEmail = user.email,
                            userProfile = user.image
                        )

                        user.permissions?.filterNotNull()?.let { permissions ->
                            sessionRepository.savePermissions(permissions)
                        }
                        user.roles?.filterNotNull()?.let { roles ->
                            sessionRepository.saveRoles(roles)
                        }

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSessionValid = true,
                                userName = user.name ?: _uiState.value.userName,
                                userEmail = user.email ?: _uiState.value.userEmail,
                                userProfile = user.image?.let { path -> Constant.getAssetUrl(path) }
                            )
                        }
                    }
                    true
                }
                is Resource.Error -> {
                    val hasToken = !sessionRepository.getToken().isNullOrEmpty()
                    if (hasToken) {
                        Log.w(TAG, "Session validation failed but token exists: ${result.message}")
                        _uiState.update { it.copy(isLoading = false) }
                    } else {
                        Log.e(TAG, "Session invalid and no token: ${result.message}")
                        handleSessionExpired()
                    }
                    hasToken
                }
                else -> false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Session check failed: ${e.message}")
            val hasToken = !sessionRepository.getToken().isNullOrEmpty()
            if (hasToken) {
                Log.w(TAG, "Exception during validation but token exists — proceeding")
                _uiState.update { it.copy(isLoading = false) }
            } else {
                handleSessionExpired()
            }
            hasToken
        }
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.LoadUserData -> loadUserData()
            is HomeEvent.LoadAttendanceStatus -> loadTodayAttendance(forceRefresh = true)
            is HomeEvent.LoadAttendanceSummary -> loadAttendanceSummary(forceRefresh = true)
            is HomeEvent.OnLogoutClick -> logout()
            is HomeEvent.OnSettingsClick -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.NavigateTo("main_screen?tab=profile"))
                }
            }
            is HomeEvent.OnNotificationClick -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.ShowToast("Notifikasi belum tersedia", ToastType.INFO))
                }
            }
            is HomeEvent.OnMenuClick -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.NavigateTo(event.route))
                }
            }
            is HomeEvent.OnFeatureComingSoon -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.ShowToast("Fitur Segera Hadir", ToastType.INFO))
                }
            }
            is HomeEvent.ToggleUpdateDetail -> {
                _uiState.update { it.copy(isUpdateDetailVisible = event.isVisible) }
            }
        }
    }

    private fun loadUserData() {
        viewModelScope.launch {
            try {
                val userName = sessionRepository.getCachedUserName() ?: ""
                val userEmail = sessionRepository.getCachedUserEmail() ?: ""
                val userProfile = sessionRepository.getCachedUserProfile()
                val userType = UserType.fromString(sessionRepository.getCachedUserType())

                _uiState.update {
                    it.copy(
                        userName = userName,
                        userEmail = userEmail,
                        userProfile = userProfile?.let { path -> Constant.getAssetUrl(path) },
                        userType = userType
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load user data: ${e.message}")
            }
        }
    }

    private fun getDataCurrentUser(){
        viewModelScope.launch {
            try {
                getCurrentUserUseCase.invoke().collect { result ->
                    when (result) {
                        is Resource.Success -> {
                            result.data?.let { currentUser ->
                                sessionRepository.saveUserType(currentUser.type.name)
                                _uiState.update { it.copy(userType = currentUser.type) }
                            }
                        }
                        is Resource.Error -> {
                            Log.e(TAG, "Failed to fetch user type: ${result.message}")
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception in getDataCurrentUser: ${e.message}")
            }
        }
    }

    private fun loadTodayAttendance(forceRefresh: Boolean = false) {
        if (!forceRefresh) {
            val now = System.currentTimeMillis()
            if (now - lastAttendanceFetchTime < ATTENDANCE_CACHE_DURATION_MS
                && _uiState.value.todayAttendance != null
            ) {
                return
            }
        }

        viewModelScope.launch {
            getTodayAttendanceUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            it.copy(isAttendanceLoading = true, attendanceError = null)
                        }
                    }
                    is Resource.Success -> {
                        lastAttendanceFetchTime = System.currentTimeMillis()
                        _uiState.update {
                            it.copy(
                                isAttendanceLoading = false,
                                todayAttendance = resource.data,
                                attendanceError = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load today attendance: ${resource.message}")
                        _uiState.update {
                            it.copy(
                                isAttendanceLoading = false,
                                attendanceError = resource.message
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun loadAttendanceSummary(forceRefresh: Boolean = false) {
        if (!forceRefresh) {
            val now = System.currentTimeMillis()
            if (now - lastSummaryFetchTime < ATTENDANCE_CACHE_DURATION_MS
                && _uiState.value.attendanceSummary != null
            ) {
                return
            }
        }

        viewModelScope.launch {
            getAttendanceSummaryUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            it.copy(isSummaryLoading = true, summaryError = null)
                        }
                    }
                    is Resource.Success -> {
                        lastSummaryFetchTime = System.currentTimeMillis()
                        _uiState.update {
                            it.copy(
                                isSummaryLoading = false,
                                attendanceSummary = resource.data,
                                summaryError = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load attendance summary: ${resource.message}")
                        _uiState.update {
                            it.copy(
                                isSummaryLoading = false,
                                summaryError = resource.message
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun loadSchoolSettings() {
        viewModelScope.launch {
            getSchoolSettingsUseCase().collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        resource.data?.let { settings ->
                            _uiState.update {
                                it.copy(
                                    appShortName = settings.appShortName.ifEmpty { "SIMSDIG" },
                                    schoolLogoUrl = settings.logoUrl
                                )
                            }
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load school settings: ${resource.message}")
                    }
                    else -> {}
                }
            }
        }
    }

    private suspend fun handleSessionExpired() {
        sessionRepository.clearSession()

        _uiState.update { 
            it.copy(
                isLoading = false,
                isSessionValid = false
            )
        }
        _effect.trySend(HomeEffect.NavigateToLogin("Sesi Anda Telah Berakhir"))
    }

    private fun logout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                signOutUseCase.invoke(success = true)

                sessionRepository.clearSession()
                sessionRepository.clearBaseUrl()

                _uiState.update { it.copy(isLoading = false) }
                _effect.trySend(HomeEffect.NavigateToLogin("Berhasil Keluar"))

            } catch (e: Exception) {
                Log.e(TAG, "Logout failed: ${e.message}")
                sessionRepository.clearSession()
                sessionRepository.clearBaseUrl()

                _uiState.update { it.copy(isLoading = false) }
                _effect.trySend(HomeEffect.NavigateToLogin())
            }
        }
    }
}
