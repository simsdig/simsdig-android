package com.android.feature.announcement.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.announcement.domain.usecase.GetAnnouncementBySlugUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pure MVVM. Public entry [load] fetches once per screen (guarded), matching the :feature:lms
 * detail pattern. Back navigation is a one-off [effect].
 */
class AnnouncementDetailViewModel(
    private val getAnnouncementBySlugUseCase: GetAnnouncementBySlugUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnnouncementDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AnnouncementDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var started = false

    fun load(slug: String) {
        if (started) return
        started = true
        loadAnnouncementDetail(slug)
    }

    fun navigateBack() {
        viewModelScope.launch {
            _effect.trySend(AnnouncementDetailEffect.NavigateBack)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun loadAnnouncementDetail(slug: String) {
        viewModelScope.launch {
            getAnnouncementBySlugUseCase(slug).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                announcement = resource.data,
                                error = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, error = resource.message) }
                        _effect.trySend(AnnouncementDetailEffect.ShowToast(resource.message ?: "Gagal memuat detail"))
                    }
                    else -> {}
                }
            }
        }
    }
}
