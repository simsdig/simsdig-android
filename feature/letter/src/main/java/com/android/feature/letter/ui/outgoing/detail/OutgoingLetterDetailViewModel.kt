package com.android.feature.letter.ui.outgoing.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.data.repository.isOutgoingLetterChanged
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.usecase.outgoing.DecideOutgoingLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.ReviewOutgoingLetterUseCase
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.ui.components.NOTE_REQUIRED_MESSAGE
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
    private val reviewOutgoingLetter: ReviewOutgoingLetterUseCase,
    private val decideOutgoingLetter: DecideOutgoingLetterUseCase,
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

    /** Opens the note sheet, but only for an answer the letter's `can` offers. */
    fun onActionClick(action: OutgoingAction) {
        val state = _uiState.value
        if (state.isSubmitting || action !in state.actions) return
        _uiState.update { it.copy(sheet = action) }
    }

    fun onDismissSheet() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(sheet = null) }
    }

    fun onVersionClick(version: OutgoingVersion) = _uiState.update { it.copy(selectedVersion = version) }

    fun onDismissVersion() = _uiState.update { it.copy(selectedVersion = null) }

    /** Sends the open sheet's answer. A blank note on a Kembalikan or Tolak never reaches the server. */
    fun submit(note: String) {
        val state = _uiState.value
        val action = state.sheet ?: return
        if (state.isSubmitting || action !in state.actions) return
        val trimmed = note.trim()
        if (action.noteRequired && trimmed.isEmpty()) {
            send(OutgoingLetterDetailEffect.ShowToast(NOTE_REQUIRED_MESSAGE))
            return
        }
        if (trimmed.length > OUTGOING_NOTE_MAX_LENGTH) return
        val optional = trimmed.ifEmpty { null }

        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result: Resource<OutgoingLetterDetail?> = when (action) {
                OutgoingAction.FORWARD -> reviewOutgoingLetter(outgoingLetterId, ReviewAction.Forward(optional))
                OutgoingAction.APPROVE -> decideOutgoingLetter(outgoingLetterId, DecisionAction.Approve(optional))
                OutgoingAction.REJECT -> decideOutgoingLetter(outgoingLetterId, DecisionAction.Reject(trimmed))
                // Routed with the bar's own priority: review first, so a Kembalikan offered under review stays a review.
                OutgoingAction.RETURN ->
                    if (state.canReview) {
                        reviewOutgoingLetter(outgoingLetterId, ReviewAction.Return(trimmed))
                    } else {
                        decideOutgoingLetter(outgoingLetterId, DecisionAction.Return(trimmed))
                    }
            }
            when (result) {
                is Resource.Success -> {
                    val fresh = result.data
                    _uiState.update {
                        it.copy(isSubmitting = false, sheet = null, changed = true, detail = fresh ?: it.detail)
                    }
                    send(OutgoingLetterDetailEffect.ShowToast(action.successMessage, isError = false))
                    if (fresh == null) load(refreshing = true)
                }
                else -> {
                    val changedUnderneath = (result as? Resource.Error<*>)?.isOutgoingLetterChanged == true
                    _uiState.update { it.copy(isSubmitting = false, sheet = if (changedUnderneath) null else it.sheet) }
                    send(OutgoingLetterDetailEffect.ShowToast(result.message ?: "Gagal memproses draf"))
                    if (changedUnderneath) load(refreshing = true)
                }
            }
        }
    }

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
