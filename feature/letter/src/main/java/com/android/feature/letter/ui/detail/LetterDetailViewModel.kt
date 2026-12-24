package com.android.feature.letter.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.usecase.DecideLetterRequestUseCase
import com.android.feature.letter.domain.usecase.DeleteLetterUseCase
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.ui.components.NOTE_REQUIRED_MESSAGE
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LetterDetailViewModel(
    private val getLetterDetailUseCase: GetLetterDetailUseCase,
    private val deleteLetterUseCase: DeleteLetterUseCase,
    private val sessionRepository: SessionRepository,
    private val decideLetterRequestUseCase: DecideLetterRequestUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val schoolTimeZone: SchoolTimeZone,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var currentLetterId: String? = null

    init {
        observeDeleteAccess()
        loadCurrentUser()
    }

    // A failed read leaves the id unknown, which hides the applicant-only fix rather than showing it to anyone.
    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUserUseCase().collect { resource ->
                if (resource is Resource.Success) {
                    val id = resource.data?.user?.id
                    _uiState.update { it.copy(currentUserId = id) }
                }
            }
        }
    }

    /** A screen above (the revise form) changed this request: read it again and tell the lists below on the way out. */
    fun onChangedBelow() {
        _uiState.update { it.copy(changed = true) }
        refresh()
    }

    private fun observeDeleteAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(canDeleteLetter = ability.can(AccessCatalog.manageLetter)) }
            }
        }
    }

    fun loadDetail(id: String) {
        currentLetterId = id
        getDetailLetter(id, isRefresh = false)
    }

    fun refresh() {
        currentLetterId?.let { getDetailLetter(it, isRefresh = true) }
    }

    fun navigateBack() = sendEffect(LetterDetailEffect.NavigateBack)

    fun navigateToRevise(id: String) = sendEffect(LetterDetailEffect.NavigateToRevise(id))

    /** Opens the note sheet, but only for an answer the letter's `can` offers. */
    fun onDecisionClick(kind: RequestDecisionKind) {
        val state = _uiState.value
        if (state.isDeciding) return
        val allowed = if (kind == RequestDecisionKind.APPROVE) state.canApprove else state.canDecline
        if (!allowed) return
        _uiState.update { it.copy(decisionSheet = kind) }
    }

    fun onDismissDecision() {
        if (_uiState.value.isDeciding) return
        _uiState.update { it.copy(decisionSheet = null) }
    }

    /** Sends the open sheet's answer. A blank note on a rejection never reaches the server. */
    fun decide(note: String) {
        val state = _uiState.value
        val kind = state.decisionSheet ?: return
        val letterId = currentLetterId ?: return
        if (state.isDeciding) return
        val trimmed = note.trim()
        if (kind.noteRequired && trimmed.isEmpty()) {
            sendEffect(LetterDetailEffect.ShowToast(NOTE_REQUIRED_MESSAGE))
            return
        }
        if (trimmed.length > REQUEST_NOTE_MAX_LENGTH) return
        val decision = when (kind) {
            RequestDecisionKind.APPROVE -> RequestDecision.Approve(trimmed.ifEmpty { null })
            RequestDecisionKind.DECLINE -> RequestDecision.Decline(trimmed)
        }

        _uiState.update { it.copy(isDeciding = true) }
        viewModelScope.launch {
            when (val result = decideLetterRequestUseCase(letterId, decision)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isDeciding = false, decisionSheet = null, changed = true) }
                    sendEffect(LetterDetailEffect.ShowSuccess(kind.successMessage))
                    getDetailLetter(letterId, isRefresh = true)
                }
                else -> {
                    _uiState.update { it.copy(isDeciding = false) }
                    sendEffect(LetterDetailEffect.ShowToast(result.message ?: "Gagal memproses pengajuan"))
                }
            }
        }
    }

    fun requestDelete() {
        _uiState.update { it.copy(isDeleteDialogVisible = true) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(isDeleteDialogVisible = false) }
    }

    fun confirmDelete() {
        val letterId = currentLetterId ?: return
        if (_uiState.value.isDeleting) return

        _uiState.update { it.copy(isDeleteDialogVisible = false, isDeleting = true) }

        viewModelScope.launch {
            when (val result = deleteLetterUseCase(letterId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isDeleting = false) }
                    sendEffect(LetterDetailEffect.LetterDeleted)
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isDeleting = false) }
                    sendEffect(LetterDetailEffect.ShowToast(result.message ?: "Gagal menghapus surat"))
                }
                else -> {}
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
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            letter = result.data,
                            schoolZone = schoolTimeZone.zone(),
                        )
                    }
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
            _effect.send(effect)
        }
    }
}
