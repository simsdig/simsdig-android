package com.android.feature.letter.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.letter.domain.usecase.DeleteLetterUseCase
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LetterDetailViewModel(
    private val getLetterDetailUseCase: GetLetterDetailUseCase,
    private val deleteLetterUseCase: DeleteLetterUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var currentLetterId: String? = null

    init {
        observeDeleteAccess()
    }

    /** The trash action only exists for a `manage:letter` holder (`manage:all` included). */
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
