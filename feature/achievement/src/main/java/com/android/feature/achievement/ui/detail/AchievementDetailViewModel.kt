package com.android.feature.achievement.ui.detail

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.achievement.data.repository.AchievementErrors
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.ui.AchievementUiMapper
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AchievementDetailViewModel(
    private val getAchievementDetailUseCase: GetAchievementDetailUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var achievementId: String? = null
    private var currentUserId: String? = null
    private var holdsVerifyAchievement: Boolean = false
    private var loaded: Achievement? = null

    init {
        observeVerifierAccess()
    }

    fun loadDetail(id: String) {
        achievementId = id
        load(id, isRefresh = false)
    }

    fun editAchievement() {
        val id = achievementId ?: return
        if (!_uiState.value.canEdit) return
        sendEffect(AchievementDetailEffect.NavigateToEdit(id))
    }

    private fun observeVerifierAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                holdsVerifyAchievement = ability.can(AccessCatalog.verifyAchievement)
                _uiState.update { it.copy(canEdit = canEdit(loaded)) }
            }
        }
    }

    private fun canEdit(achievement: Achievement?): Boolean {
        if (achievement == null) return false
        if (holdsVerifyAchievement) return true

        val submitter = achievement.submittedById ?: return false
        if (submitter != currentUserId) return false
        if (ParticipantType.fromApiKey(achievement.participantType) == ParticipantType.SCHOOL) return false

        return !achievement.status.equals(APPROVED_STATUS, ignoreCase = true)
    }

    private suspend fun loadCurrentUser() {
        if (currentUserId != null) return
        getCurrentUserUseCase().collect { resource ->
            if (resource is Resource.Success) currentUserId = resource.data?.user?.id
        }
    }

    fun refresh() {
        achievementId?.let { load(it, isRefresh = true) }
    }

    fun navigateBack() = sendEffect(AchievementDetailEffect.NavigateBack)

    private fun load(id: String, isRefresh: Boolean) {
        viewModelScope.launch {
            loadCurrentUser()

            getAchievementDetailUseCase(id).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        if (isRefresh) it.copy(isRefreshing = true)
                        else it.copy(isLoading = true, error = null, isForbidden = false)
                    }

                    is Resource.Success -> {
                        val achievement = resource.data
                        loaded = achievement
                        val detail = achievement?.let(AchievementUiMapper::toDetailUiModel)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                achievement = detail,
                                error = null,
                                isForbidden = false,
                                canEdit = canEdit(achievement)
                            )
                        }
                    }

                    is Resource.Error -> {
                        val message = resource.message ?: "Terjadi kesalahan"
                        Log.e(TAG, "Error loading achievement $id: $message")
                        loaded = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                achievement = null,
                                error = message,
                                isForbidden = AchievementErrors.isDetailForbidden(message),
                                canEdit = false
                            )
                        }
                        if (isRefresh) sendEffect(AchievementDetailEffect.ShowToast(message))
                    }

                    else -> {}
                }
            }
        }
    }

    private fun sendEffect(effect: AchievementDetailEffect) {
        viewModelScope.launch { _effect.trySend(effect) }
    }

    private companion object {
        const val TAG = "AchievementDetailVM"

        const val APPROVED_STATUS = "APPROVED"
    }
}
