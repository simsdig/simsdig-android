package com.android.feature.studentcard.ui.card

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

    /**
     * Re-read on every entry, and never from a cache.
     *
     * The card is a live document — emptying one profile field locks it again silently — and the
     * bytes belong to a request Core never stored, so there is nothing here worth keeping between
     * visits.
     */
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

    /**
     * Writes the card the screen is already showing to Downloads. No second request: the bytes that
     * rendered the preview are the bytes that get written, so what the student saves is exactly what
     * they just looked at.
     */
    fun onDownloadClick(context: Context) {
        val document = _uiState.value.card ?: return
        if (_uiState.value.isDownloading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isDownloading = true) }
            try {
                val uri = StudentCardExporter.saveToDownloads(context, document)
                _effect.send(StudentCardEffect.CardSaved(uri = uri, mimeType = document.mimeType))
            } catch (e: Exception) {
                _effect.send(
                    StudentCardEffect.ShowToast(e.message ?: "Gagal menyimpan kartu pelajar"),
                )
            } finally {
                _uiState.update { it.copy(isDownloading = false) }
            }
        }
    }

    /**
     * The request that actually decides. [getEligibility] can answer with a status this build has
     * never seen, and Core refuses here with the specific reason — a missing letterhead line, an
     * empty institution logo, a vacant signing position (Core CR-798) — so a refusal at this point
     * is rendered, not treated as a failure to load.
     */
    private suspend fun fetchCard() {
        when (val card = getCard()) {
            is StudentCardOutcome.Refused ->
                _uiState.update { it.copy(isLoading = false, refusal = card.reason) }

            is StudentCardOutcome.Success ->
                _uiState.update { it.copy(isLoading = false, card = card.value) }
        }
    }
}
