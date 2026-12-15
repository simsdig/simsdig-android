package com.android.feature.letter.ui.outgoing.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingLetterUseCase
import com.android.feature.letter.navigation.LetterRoutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OutgoingLetterDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val getOutgoingLetter: GetOutgoingLetterUseCase,
) : ViewModel() {

    val outgoingLetterId: String = savedStateHandle[LetterRoutes.OUTGOING_LETTER_ID_ARG] ?: ""

    private val _uiState = MutableStateFlow(OutgoingLetterDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<OutgoingLetterDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        load(refreshing = false)
    }

    fun onRefresh() = load(refreshing = true)

    fun onRetry() = load(refreshing = false)

    fun onVersionClick(version: OutgoingVersion) = _uiState.update { it.copy(selectedVersion = version) }

    fun onDismissVersion() = _uiState.update { it.copy(selectedVersion = null) }

    fun navigateBack() = send(OutgoingLetterDetailEffect.NavigateBack)

    private fun load(refreshing: Boolean) {
        _uiState.update { it.copy(isLoading = !refreshing && it.detail == null, isRefreshing = refreshing, error = null) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val result = getOutgoingLetter(outgoingLetterId)
            val data = result.data
            if (result is Resource.Success && data != null) {
                _uiState.update { it.copy(isLoading = false, isRefreshing = false, detail = data) }
            } else {
                val message = result.message ?: "Gagal memuat draf surat"
                val keepsContent = _uiState.value.detail != null
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = if (keepsContent) null else message)
                }
                if (keepsContent) send(OutgoingLetterDetailEffect.ShowToast(message))
            }
        }
    }

    private fun send(effect: OutgoingLetterDetailEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}
