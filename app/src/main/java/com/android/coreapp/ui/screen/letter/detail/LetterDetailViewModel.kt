package com.android.coreapp.ui.screen.letter.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.domain.common.Resource
import com.android.domain.usecase.letter.GetLetterDetailUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LetterDetailViewModel(
     private val getLetterDetailUseCase: GetLetterDetailUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var currentLetterId: String? = null

    fun onEvent(event: LetterDetailEvent) {
        when (event) {
            is LetterDetailEvent.LoadDetail -> {
                currentLetterId = event.id
                getDetailLetter(event.id, isRefresh = false)
            }
            is LetterDetailEvent.Refresh -> {
                currentLetterId?.let { getDetailLetter(it, isRefresh = true) }
            }
            is LetterDetailEvent.NavigateBack -> {
                sendEffect(LetterDetailEffect.NavigateBack)
            }
            is LetterDetailEvent.NavigateToRevise -> {
                sendEffect(LetterDetailEffect.NavigateToRevise(event.id))
            }
        }
    }

    private fun getDetailLetter(id: String, isRefresh: Boolean) {
        viewModelScope.launch {
            if (isRefresh) {
                _uiState.update { it.copy(isRefreshing = true, error = null) }
            } else {
                _uiState.update { it.copy(isLoading = true, error = null) }
            }
            when (val result = getLetterDetailUseCase(id)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, letter = result.data) }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = result.message) }
                    sendEffect(LetterDetailEffect.ShowToast(result.message ?: "An error occurred"))
                }
                is Resource.Loading -> {
                    _uiState.update { it.copy(isLoading = true) }
                }

                else -> {}
            }
        }
    }

    private fun sendEffect(effect: LetterDetailEffect) {
        viewModelScope.launch {
            _effect.trySend(effect)
        }
    }
}