package com.android.feature.studentcard.ui.card

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.designsystem.components.files.discardDocument
import com.android.feature.studentcard.domain.model.StudentCardOutcome
import com.android.feature.studentcard.domain.usecase.GetStudentCardEligibilityUseCase
import com.android.feature.studentcard.domain.usecase.GetStudentCardUseCase
import com.android.feature.studentcard.util.StudentCardExporter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StudentCardViewModel(
    private val getEligibility: GetStudentCardEligibilityUseCase,
    private val getCard: GetStudentCardUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentCardUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<StudentCardEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, card = null, blockers = emptyList(), refusal = null)
            }

            when (val eligibility = getEligibility()) {
                is StudentCardOutcome.Refused -> {
                    _uiState.update { it.copy(isLoading = false, refusal = eligibility.reason) }
                }

                is StudentCardOutcome.Success -> {
                    val value = eligibility.value
                    _uiState.update { it.copy(status = value.status, blockers = value.blockers) }

                    if (value.eligible) {
                        fetchCard()
                    } else {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
            }
        }
    }

    fun onRetry() = load()

    fun onFixProfileClick() {
        viewModelScope.launch { _effect.send(StudentCardEffect.NavigateToEditProfile) }
    }

    fun onBackClick() {
        viewModelScope.launch { _effect.send(StudentCardEffect.NavigateBack) }
    }

    /** [destination] is where the user chose to save below API 29; null saves to Downloads. */
    fun onDownloadClick(context: Context, destination: Uri? = null) {
        val document = _uiState.value.card
        if (document == null || _uiState.value.isDownloading) {
            // The picker already created this file; nothing will write it now.
            if (destination != null) viewModelScope.launch { discardDocument(context, destination) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isDownloading = true) }
            try {
                val uri = StudentCardExporter.save(context, document, destination)
                _effect.send(
                    StudentCardEffect.CardSaved(
                        uri = uri,
                        mimeType = document.mimeType,
                        inDownloads = destination == null,
                    ),
                )
            } catch (e: Exception) {
                _effect.send(
                    StudentCardEffect.ShowToast(e.message ?: "Gagal menyimpan kartu pelajar"),
                )
            } finally {
                _uiState.update { it.copy(isDownloading = false) }
            }
        }
    }

    private suspend fun fetchCard() {
        when (val card = getCard()) {
            is StudentCardOutcome.Refused ->
                _uiState.update { it.copy(isLoading = false, refusal = card.reason) }

            is StudentCardOutcome.Success ->
                _uiState.update { it.copy(isLoading = false, card = card.value) }
        }
    }
}
