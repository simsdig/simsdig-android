package com.android.feature.letter.ui.disposition.forward

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.usecase.disposition.ForwardDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.ui.disposition.components.RecipientPickerController
import com.android.feature.letter.ui.disposition.components.SelectedRecipient
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DispositionForwardViewModel(
    savedStateHandle: SavedStateHandle,
    private val getLetterDisposition: GetLetterDispositionUseCase,
    private val forwardDisposition: ForwardDispositionUseCase,
    getRecipientOptions: GetRecipientOptionsUseCase,
) : ViewModel() {

    private val incomingLetterId: String = savedStateHandle[LetterRoutes.INCOMING_LETTER_ID_ARG] ?: ""

    private val _uiState = MutableStateFlow(DispositionForwardUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<DispositionForwardEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    // A disposition never goes back to its holder, so the holder is hidden from the picker.
    val picker = RecipientPickerController(viewModelScope, getRecipientOptions, excludedPersonId = { _uiState.value.holderId })

    init {
        load()
    }

    // The disposition id is not in the route (the push carries the letter id), so it is read here.
    fun load() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val result = getLetterDisposition(incomingLetterId)
            val view = result.data
            val disposition = view?.disposition
            when {
                result !is Resource.Success || view == null ->
                    fail(result.message ?: "Gagal memuat disposisi")
                disposition == null || !view.can.forward ->
                    fail("Disposisi ini tidak bisa Anda teruskan")
                else -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        dispositionId = disposition.id,
                        holderId = disposition.item.holder?.id,
                        subject = disposition.item.letter.subject,
                        deadline = disposition.item.deadline,
                    )
                }
            }
        }
    }

    fun onRecipientSelected(selected: SelectedRecipient) {
        picker.dismiss()
        _uiState.update { it.copy(recipient = selected, errors = it.errors - ForwardField.RECIPIENT) }
    }

    fun onInstructionChange(instruction: Instruction) {
        _uiState.update { it.copy(instruction = instruction, errors = it.errors - ForwardField.INSTRUCTION) }
    }

    fun onNoteChange(note: String) {
        _uiState.update { it.copy(note = note.take(FORWARD_NOTE_MAX), errors = it.errors - ForwardField.NOTE) }
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        val errors = buildMap {
            if (state.recipient == null) put(ForwardField.RECIPIENT, "Pilih penerima")
            if (state.instruction == null) put(ForwardField.INSTRUCTION, "Pilih instruksi")
        }
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            send(DispositionForwardEffect.ShowToast("Mohon lengkapi formulir dengan benar"))
            return
        }
        val dispositionId = state.dispositionId ?: return
        val recipient = state.recipient ?: return
        val instruction = state.instruction ?: return
        _uiState.update { it.copy(isSubmitting = true, errors = emptyMap()) }
        viewModelScope.launch {
            // The request has no deadline: the one the principal set stays.
            val result = forwardDisposition(dispositionId, recipient.recipient, instruction, state.note.trim().ifEmpty { null })
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    send(DispositionForwardEffect.ShowToast("Disposisi diteruskan", isError = false))
                    send(DispositionForwardEffect.Done)
                }
                is Resource.Error -> {
                    val known = setOf(ForwardField.RECIPIENT, ForwardField.INSTRUCTION, ForwardField.NOTE)
                    val server = result.fieldErrors.filter { it.field in known }.associate { it.field to it.message }
                    _uiState.update { it.copy(isSubmitting = false, errors = it.errors + server) }
                    send(DispositionForwardEffect.ShowToast(result.message ?: "Gagal meneruskan disposisi"))
                }
                else -> _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun navigateBack() = send(DispositionForwardEffect.NavigateBack)

    private fun fail(message: String) {
        _uiState.update { it.copy(isLoading = false, loadError = message) }
    }

    private fun send(effect: DispositionForwardEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}
