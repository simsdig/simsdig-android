package com.android.feature.letter.ui.disposition.dispose

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.usecase.disposition.DisposeLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetIncomingLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.ui.disposition.DispositionFormat
import com.android.feature.letter.ui.disposition.components.RecipientPickerController
import com.android.feature.letter.ui.disposition.components.SelectedRecipient
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

class DispositionDisposeViewModel(
    savedStateHandle: SavedStateHandle,
    private val getIncomingLetter: GetIncomingLetterUseCase,
    private val getLetterDisposition: GetLetterDispositionUseCase,
    private val disposeLetter: DisposeLetterUseCase,
    getRecipientOptions: GetRecipientOptionsUseCase,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val incomingLetterId: String = savedStateHandle[LetterRoutes.INCOMING_LETTER_ID_ARG] ?: ""

    private val _uiState = MutableStateFlow(DispositionDisposeUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<DispositionDisposeEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    val picker = RecipientPickerController(viewModelScope, getRecipientOptions)

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val (letter, view) = coroutineScope {
                val letterCall = async { getIncomingLetter(incomingLetterId) }
                val viewCall = async { getLetterDisposition(incomingLetterId) }
                letterCall.await() to viewCall.await()
            }
            val letterData = letter.data
            val viewData = view.data
            when {
                letter !is Resource.Success || letterData == null ->
                    fail(letter.message ?: "Gagal memuat surat")
                view !is Resource.Success || viewData == null ->
                    fail(view.message ?: "Gagal memuat surat")
                !viewData.can.dispose || viewData.disposition != null ->
                    fail("Surat ini tidak bisa Anda disposisikan")
                else -> _uiState.update { state ->
                    val nature = letterData.nature.takeIf { it in SELECTABLE_NATURES } ?: Nature.ORDINARY
                    val defaults = viewData.defaultDeadlines.orEmpty()
                    state.copy(
                        isLoading = false,
                        letter = letterData,
                        defaultDeadlines = defaults,
                        nature = nature,
                        deadline = if (state.deadlineEdited) state.deadline else defaults[nature].orEmpty(),
                    )
                }
            }
        }
    }

    fun onNatureChange(nature: Nature) {
        _uiState.update { state ->
            state.copy(
                nature = nature,
                // The deadline follows the nature until the user picks a date by hand.
                deadline = if (state.deadlineEdited) state.deadline else state.defaultDeadlines[nature].orEmpty(),
                errors = state.errors - DisposeField.DEADLINE,
            )
        }
    }

    fun onDeadlineChange(deadline: String) {
        _uiState.update { it.copy(deadline = deadline, deadlineEdited = true, errors = it.errors - DisposeField.DEADLINE) }
    }

    fun onRecipientSelected(selected: SelectedRecipient) {
        picker.dismiss()
        _uiState.update { it.copy(recipient = selected, errors = it.errors - DisposeField.RECIPIENT) }
    }

    fun onInstructionChange(instruction: Instruction) {
        _uiState.update { it.copy(instruction = instruction, errors = it.errors - DisposeField.INSTRUCTION) }
    }

    fun onNoteChange(note: String) {
        _uiState.update { it.copy(note = note.take(DISPOSITION_NOTE_MAX), errors = it.errors - DisposeField.NOTE) }
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        val errors = validate(state)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            send(DispositionDisposeEffect.ShowToast("Mohon lengkapi formulir dengan benar"))
            return
        }
        val recipient = state.recipient ?: return
        val instruction = state.instruction ?: return
        _uiState.update { it.copy(isSubmitting = true, errors = emptyMap()) }
        viewModelScope.launch {
            val result = disposeLetter(
                incomingLetterId,
                state.nature,
                recipient.recipient,
                instruction,
                state.note.trim().ifEmpty { null },
                state.deadline.ifBlank { null },
            )
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    send(DispositionDisposeEffect.ShowToast("Disposisi terkirim", isError = false))
                    send(DispositionDisposeEffect.Done)
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errors = it.errors + serverErrors(result.fieldErrors)) }
                    send(DispositionDisposeEffect.ShowToast(result.message ?: "Gagal mengirim disposisi"))
                }
                else -> _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun navigateBack() = send(DispositionDisposeEffect.NavigateBack)

    private fun validate(state: DispositionDisposeUiState): Map<String, String> = buildMap {
        if (state.recipient == null) put(DisposeField.RECIPIENT, "Pilih penerima disposisi")
        if (state.instruction == null) put(DisposeField.INSTRUCTION, "Pilih instruksi")
        if (state.note.length > DISPOSITION_NOTE_MAX) put(DisposeField.NOTE, "Maksimal $DISPOSITION_NOTE_MAX karakter")
        val deadline = DispositionFormat.parseDay(state.deadline.ifBlank { null })
        if (state.deadline.isNotBlank() && deadline == null) {
            put(DisposeField.DEADLINE, "Tanggal tidak valid")
        } else if (deadline != null && deadline.isBefore(LocalDate.now(clock))) {
            put(DisposeField.DEADLINE, "Batas waktu tidak boleh sebelum hari ini")
        }
    }

    // Core's request keys, mapped explicitly; an unmapped one is already in the toast message.
    private fun serverErrors(fieldErrors: List<FieldError>): Map<String, String> {
        val known = setOf(DisposeField.RECIPIENT, DisposeField.INSTRUCTION, DisposeField.NOTE, DisposeField.DEADLINE)
        return fieldErrors.filter { it.field in known }.associate { it.field to it.message }
    }

    private fun fail(message: String) {
        _uiState.update { it.copy(isLoading = false, loadError = message) }
    }

    private fun send(effect: DispositionDisposeEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}
