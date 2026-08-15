package com.android.feature.achievement.ui.list

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.achievement.domain.usecase.GetMyAchievementsUseCase
import com.android.feature.achievement.ui.AchievementUiMapper
import com.android.feature.achievement.ui.components.FILTER_ALL
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AchievementListViewModel(
    private val getMyAchievementsUseCase: GetMyAchievementsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadAchievements()
    }

    fun selectFilter(filter: String) {
        _uiState.update { it.copy(selectedFilter = filter) }
        filterAchievements()
    }

    fun refresh() = loadAchievements(isRefresh = true)

    fun navigateBack() = sendEffect(AchievementListEffect.NavigateBack)

    fun navigateToCreate() = sendEffect(AchievementListEffect.NavigateToCreate)

    fun openAchievement(achievementId: String) {
        if (achievementId.isBlank()) return
        sendEffect(AchievementListEffect.NavigateToDetail(achievementId))
    }

    private fun loadAchievements(isRefresh: Boolean = false) {
        viewModelScope.launch {
            getMyAchievementsUseCase(forceRefresh = isRefresh).collect { resource ->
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
                        filterAchievements()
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

    private fun filterAchievements() {
        val state = _uiState.value
        val filtered = if (state.selectedFilter == FILTER_ALL) {
            state.achievements
        } else {
            state.achievements.filter { it.type.label == state.selectedFilter }
        }
        _uiState.update { it.copy(filteredAchievements = filtered) }
    }

    private fun sendEffect(effect: AchievementListEffect) {
        viewModelScope.launch { _effect.trySend(effect) }
    }
}
