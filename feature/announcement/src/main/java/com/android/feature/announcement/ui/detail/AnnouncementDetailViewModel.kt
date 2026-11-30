package com.android.feature.announcement.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.announcement.data.repository.AnnouncementErrors
import com.android.feature.announcement.domain.usecase.GetAnnouncementByIdUseCase
import com.android.feature.announcement.domain.usecase.GetAnnouncementBySlugUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AnnouncementDetailViewModel(
    private val getAnnouncementBySlugUseCase: GetAnnouncementBySlugUseCase,
    private val getAnnouncementByIdUseCase: GetAnnouncementByIdUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnnouncementDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AnnouncementDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var started = false

    fun load(ref: AnnouncementRef) {
        if (started) return
        started = true
        loadAnnouncementDetail(ref)
    }

    fun navigateBack() {
        viewModelScope.launch {
            _effect.trySend(AnnouncementDetailEffect.NavigateBack)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun loadAnnouncementDetail(ref: AnnouncementRef) {
        val source = when (ref) {
            is AnnouncementRef.Slug -> getAnnouncementBySlugUseCase(ref.value)
            is AnnouncementRef.Id -> getAnnouncementByIdUseCase(ref.value)
        }
        viewModelScope.launch {
            source.collect { resource ->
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
                        if (AnnouncementErrors.isNotFound(resource.code)) {
                            _uiState.update { it.copy(isLoading = false, isNotFound = true, error = null) }
                            return@collect
                        }
                        _uiState.update { it.copy(isLoading = false, error = resource.message) }
                        _effect.trySend(AnnouncementDetailEffect.ShowToast(resource.message ?: "Gagal memuat detail"))
                    }
                    else -> {}
                }
            }
        }
    }
}
