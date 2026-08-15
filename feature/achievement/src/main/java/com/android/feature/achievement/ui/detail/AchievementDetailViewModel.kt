package com.android.feature.achievement.ui.detail

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.achievement.data.repository.AchievementErrors
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.ui.AchievementUiMapper
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AchievementDetailViewModel(
    private val getAchievementDetailUseCase: GetAchievementDetailUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var achievementId: String? = null

    fun loadDetail(id: String) {
        achievementId = id
        load(id, isRefresh = false)
    }

    fun refresh() {
        achievementId?.let { load(it, isRefresh = true) }
    }

    fun navigateBack() = sendEffect(AchievementDetailEffect.NavigateBack)

    private fun load(id: String, isRefresh: Boolean) {
        viewModelScope.launch {
            getAchievementDetailUseCase(id).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        if (isRefresh) it.copy(isRefreshing = true)
                        else it.copy(isLoading = true, error = null, isForbidden = false)
                    }

                    is Resource.Success -> {
                        val detail = resource.data?.let(AchievementUiMapper::toDetailUiModel)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                achievement = detail,
                                error = null,
                                isForbidden = false
                            )
                        }
                    }

                    is Resource.Error -> {
                        val message = resource.message ?: "Terjadi kesalahan"
                        Log.e(TAG, "Error loading achievement $id: $message")
                        // A refusal replaces whatever was on screen: keeping the previously loaded
                        // row visible under an error would show a reader an achievement the server
                        // has just said is not theirs.
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                achievement = null,
                                error = message,
                                isForbidden = AchievementErrors.isDetailForbidden(message)
                            )
                        }
                        // The toast is for a refresh, where the error would otherwise land silently
                        // behind content that is still on screen.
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
    }
}
