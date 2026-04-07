package com.android.coreapp.ui.screen.announcement.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.domain.common.Resource
import com.android.domain.usecase.announcement.GetAnnouncementByIdUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AnnouncementDetailViewModel(
    private val getAnnouncementByIdUseCase: GetAnnouncementByIdUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnnouncementDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AnnouncementDetailEffect>()
    val effect = _effect.receiveAsFlow()

    fun onEvent(event: AnnouncementDetailEvent) {
        when (event) {
            is AnnouncementDetailEvent.LoadDetail -> {
                loadAnnouncementDetail(event.id)
            }
            is AnnouncementDetailEvent.NavigateBack -> {
                viewModelScope.launch {
                    _effect.trySend(AnnouncementDetailEffect.NavigateBack)
                }
            }
            is AnnouncementDetailEvent.ClearError -> {
                _uiState.update { it.copy(error = null) }
            }
        }
    }

    private fun loadAnnouncementDetail(id: Int) {
        viewModelScope.launch {
            getAnnouncementByIdUseCase(id).collect { resource ->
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
