package com.android.feature.letter.ui.disposition.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.domain.usecase.disposition.CommentDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetIncomingLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.navigation.LetterRoutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DispositionDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val getIncomingLetter: GetIncomingLetterUseCase,
    private val getLetterDisposition: GetLetterDispositionUseCase,
    private val commentDisposition: CommentDispositionUseCase,
) : ViewModel() {

    val incomingLetterId: String = savedStateHandle[LetterRoutes.INCOMING_LETTER_ID_ARG] ?: ""

    private val _uiState = MutableStateFlow(DispositionDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<DispositionDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        load(refreshing = false)
    }

    fun onRefresh() = load(refreshing = true)

    fun onRetry() = load(refreshing = false)

    /** A child screen (dispose, forward, close) finished with a change. */
    fun onChildChanged() {
        _uiState.update { it.copy(changed = true) }
        load(refreshing = true)
    }

    fun onCommentChange(text: String) {
        _uiState.update { it.copy(commentText = text.take(COMMENT_MAX_LENGTH)) }
    }

    fun sendComment() {
        val state = _uiState.value
        val dispositionId = state.disposition?.id ?: return
        if (!state.canSendComment) return
        _uiState.update { it.copy(isSendingComment = true) }
        viewModelScope.launch {
            when (val result = commentDisposition(dispositionId, state.commentText.trim())) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSendingComment = false, commentText = "", changed = true) }
                    send(DispositionDetailEffect.ShowToast("Komentar terkirim", isError = false))
                    load(refreshing = true)
                }
                else -> {
                    _uiState.update { it.copy(isSendingComment = false) }
                    send(DispositionDetailEffect.ShowToast(result.message ?: "Gagal mengirim komentar"))
                }
            }
        }
    }

    fun onDispose() = send(DispositionDetailEffect.NavigateToDispose)
    fun onForward() = send(DispositionDetailEffect.NavigateToForward)
    fun onClose() = send(DispositionDetailEffect.NavigateToClose)
    fun navigateBack() = send(DispositionDetailEffect.NavigateBack)

    private fun load(refreshing: Boolean) {
        _uiState.update { it.copy(isLoading = !refreshing && it.view == null, isRefreshing = refreshing, error = null) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // Independent reads, so the screen waits for the slower one rather than for both in turn.
            val (letter, view) = coroutineScope {
                val letterCall = async { getIncomingLetter(incomingLetterId) }
                val viewCall = async { getLetterDisposition(incomingLetterId) }
                letterCall.await() to viewCall.await()
            }
            if (letter is Resource.Success && view is Resource.Success && letter.data != null && view.data != null) {
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, letter = letter.data, view = view.data)
                }
            } else {
                val message = (if (letter !is Resource.Success) letter.message else view.message)
                    ?: "Gagal memuat disposisi"
                val keepsContent = _uiState.value.view != null
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = if (keepsContent) null else message)
                }
                if (keepsContent) send(DispositionDetailEffect.ShowToast(message))
            }
        }
    }

    private fun send(effect: DispositionDetailEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}
