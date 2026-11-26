package com.android.feature.achievement.ui.list

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.achievement.domain.usecase.GetAchievementsUseCase
import com.android.feature.achievement.domain.usecase.GetMyAchievementsUseCase
import com.android.feature.achievement.ui.AchievementUiMapper
import com.android.feature.achievement.ui.components.AchievementStatusFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AchievementListViewModel(
    private val getMyAchievementsUseCase: GetMyAchievementsUseCase,
    private val getAchievementsUseCase: GetAchievementsUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementListUiState(isLoading = true))
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementListEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    /** A newer read replaces the one in flight, so a slow answer for an old status cannot land last. */
    private var loadJob: Job? = null

    init {
        observeVerifierAccess()
    }

    /**
     * The first emission is the first load: which route to read depends on the grant, so nothing is
     * requested before it is known.
     */
    private fun observeVerifierAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow()
                .map { it.can(AccessCatalog.verifyAchievement) }
                .distinctUntilChanged()
                .collect { verifier ->
                    _uiState.update {
                        it.copy(
                            isVerifier = verifier,
                            selectedStatus = if (verifier) it.selectedStatus else AchievementStatusFilter.ALL
                        )
                    }
                    loadAchievements()
                }
        }
    }

    fun selectFilter(filter: String) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun selectStatus(status: AchievementStatusFilter) {
        val state = _uiState.value
        if (!state.isVerifier || state.selectedStatus == status) return
        _uiState.update { it.copy(selectedStatus = status) }
        loadAchievements()
    }

    fun refresh() = loadAchievements(isRefresh = true)

    fun navigateBack() = sendEffect(AchievementListEffect.NavigateBack)

    fun navigateToCreate() = sendEffect(AchievementListEffect.NavigateToCreate)

    fun openAchievement(achievementId: String) {
        if (achievementId.isBlank()) return
        sendEffect(AchievementListEffect.NavigateToDetail(achievementId))
    }

    private fun loadAchievements(isRefresh: Boolean = false) {
        loadJob?.cancel()
        val state = _uiState.value
        val source = if (state.isVerifier) {
            getAchievementsUseCase(status = state.selectedStatus.apiKey)
        } else {
            getMyAchievementsUseCase(forceRefresh = isRefresh)
        }
        loadJob = viewModelScope.launch {
            source.collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            if (isRefresh) it.copy(isRefreshing = true)
                            else it.copy(isLoading = true)
                        }
                    }
                    is Resource.Success -> {
                        val list = resource.data?.map { AchievementUiMapper.toUiModel(it) } ?: emptyList()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                achievements = list,
                                error = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        sendEffect(AchievementListEffect.ShowToast(resource.message ?: "Terjadi kesalahan"))
                        Log.e("AchievementListVM", "Error loading achievements: ${resource.message}")
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                error = resource.message ?: "Terjadi kesalahan"
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun sendEffect(effect: AchievementListEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}
