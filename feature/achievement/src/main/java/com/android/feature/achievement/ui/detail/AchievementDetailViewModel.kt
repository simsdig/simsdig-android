package com.android.feature.achievement.ui.detail

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.achievement.data.repository.AchievementErrors
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.domain.usecase.DeleteAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.VerifyAchievementUseCase
import com.android.feature.achievement.ui.AchievementUiMapper
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AchievementDetailViewModel(
    private val getAchievementDetailUseCase: GetAchievementDetailUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val sessionRepository: SessionRepository,
    private val verifyAchievementUseCase: VerifyAchievementUseCase,
    private val deleteAchievementUseCase: DeleteAchievementUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var achievementId: String? = null
    private var currentUserId: String? = null
    private var holdsVerifyAchievement: Boolean = false
    private var loaded: Achievement? = null

    init {
        observeVerifierAccess()
    }

    fun loadDetail(id: String) {
        achievementId = id
        load(id, isRefresh = false)
    }

    fun editAchievement() {
        val id = achievementId ?: return
        if (!_uiState.value.canEdit) return
        sendEffect(AchievementDetailEffect.NavigateToEdit(id))
    }

    private fun observeVerifierAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                holdsVerifyAchievement = ability.can(AccessCatalog.verifyAchievement)
                _uiState.update { it.withAccess(loaded) }
            }
        }
    }

    private fun AchievementDetailUiState.withAccess(achievement: Achievement?) = copy(
        canEdit = canEdit(achievement),
        canVerify = holdsVerifyAchievement && achievement != null &&
            achievement.status.equals(PENDING_STATUS, ignoreCase = true),
        canDelete = holdsVerifyAchievement && achievement != null
    )

    private fun canEdit(achievement: Achievement?): Boolean {
        if (achievement == null) return false
        if (holdsVerifyAchievement) return true

        val submitter = achievement.submittedById ?: return false
        if (submitter != currentUserId) return false
        if (ParticipantType.fromApiKey(achievement.participantType) == ParticipantType.SCHOOL) return false

        return !achievement.status.equals(APPROVED_STATUS, ignoreCase = true)
    }

    private suspend fun loadCurrentUser() {
        if (currentUserId != null) return
        getCurrentUserUseCase().collect { resource ->
            if (resource is Resource.Success) currentUserId = resource.data?.user?.id
        }
    }

    fun refresh() {
        achievementId?.let { load(it, isRefresh = true) }
    }

    fun approve() {
        val state = _uiState.value
        if (!state.canVerify || state.isActing) return
        verify(approve = true, note = null)
    }

    fun openRejectDialog() {
        val state = _uiState.value
        if (!state.canVerify || state.isActing) return
        _uiState.update { it.copy(rejectDialog = RejectDialogState(isVisible = true)) }
    }

    fun updateRejectNote(note: String) {
        _uiState.update { it.copy(rejectDialog = it.rejectDialog.copy(note = note, error = null)) }
    }

    fun dismissRejectDialog() {
        if (_uiState.value.isActing) return
        _uiState.update { it.copy(rejectDialog = RejectDialogState()) }
    }

    fun submitReject() {
        val state = _uiState.value
        if (!state.canVerify || state.isActing || !state.rejectDialog.isVisible) return

        val note = state.rejectDialog.note.trim()
        val refusal = when {
            note.isEmpty() -> "Alasan penolakan wajib diisi"
            note.length > MAX_NOTE_LENGTH -> "Alasan penolakan maksimal $MAX_NOTE_LENGTH karakter"
            else -> null
        }
        if (refusal != null) {
            _uiState.update { it.copy(rejectDialog = it.rejectDialog.copy(error = refusal)) }
            return
        }
        verify(approve = false, note = note)
    }

    fun requestDelete() {
        val state = _uiState.value
        if (!state.canDelete || state.isActing) return
        _uiState.update { it.copy(isDeleteConfirmVisible = true) }
    }

    fun dismissDelete() {
        _uiState.update { it.copy(isDeleteConfirmVisible = false) }
    }

    fun confirmDelete() {
        val state = _uiState.value
        val id = achievementId ?: return
        if (!state.isDeleteConfirmVisible || !state.canDelete || state.isActing) return

        _uiState.update { it.copy(isActing = true, isDeleteConfirmVisible = false) }
        viewModelScope.launch {
            deleteAchievementUseCase(id).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(isActing = false) }
                        sendEffect(AchievementDetailEffect.Deleted("Prestasi dihapus"))
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isActing = false) }
                        // Gone already, so the outcome is the one the user asked for.
                        if (ApiErrorCode.matches(resource.code, AchievementErrors.RECORD_NOT_FOUND_CODE)) {
                            sendEffect(AchievementDetailEffect.Deleted("Prestasi sudah dihapus"))
                        } else {
                            sendEffect(errorMessage(resource.message))
                        }
                    }

                    else -> {}
                }
            }
        }
    }

    private fun verify(approve: Boolean, note: String?) {
        val id = achievementId ?: return
        _uiState.update { it.copy(isActing = true) }
        viewModelScope.launch {
            verifyAchievementUseCase(id, approve, note).collect { resource ->
                when (resource) {
                    is Resource.Success -> onVerified(id, resource.data, approve)
                    is Resource.Error -> onVerifyFailed(id, resource)
                    else -> {}
                }
            }
        }
    }

    private fun onVerified(id: String, achievement: Achievement?, approved: Boolean) {
        loaded = achievement ?: loaded
        _uiState.update {
            val updated = it.copy(
                isActing = false,
                rejectDialog = RejectDialogState(),
                achievement = achievement?.let(AchievementUiMapper::toDetailUiModel) ?: it.achievement
            )
            updated.withAccess(loaded)
        }
        if (achievement == null) load(id, isRefresh = true)
        sendEffect(
            AchievementDetailEffect.ShowMessage(
                if (approved) "Prestasi disetujui" else "Prestasi ditolak",
                ToastType.SUCCESS
            )
        )
        sendEffect(AchievementDetailEffect.ListChanged)
    }

    private fun onVerifyFailed(id: String, error: Resource.Error<*>) {
        val noteError = error.fieldErrors.firstOrNull { it.field == "note" }?.message
        // Another verifier acted first: the buttons and status here are stale, not merely refused.
        val alreadyDecided = ApiErrorCode.matches(error.code, AchievementErrors.VERIFY_NOT_PENDING_CODE)
        _uiState.update {
            it.copy(
                isActing = false,
                rejectDialog = when {
                    alreadyDecided -> RejectDialogState()
                    it.rejectDialog.isVisible && noteError != null -> it.rejectDialog.copy(error = noteError)
                    else -> it.rejectDialog
                }
            )
        }
        sendEffect(errorMessage(error.message))
        if (alreadyDecided) {
            load(id, isRefresh = true)
            sendEffect(AchievementDetailEffect.ListChanged)
        }
    }

    private fun errorMessage(message: String?) =
        AchievementDetailEffect.ShowMessage(message ?: "Terjadi kesalahan", ToastType.ERROR)

    fun navigateBack() = sendEffect(AchievementDetailEffect.NavigateBack)

    private fun load(id: String, isRefresh: Boolean) {
        viewModelScope.launch {
            loadCurrentUser()

            getAchievementDetailUseCase(id).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        if (isRefresh) it.copy(isRefreshing = true)
                        else it.copy(isLoading = true, error = null, isForbidden = false)
                    }

                    is Resource.Success -> {
                        val achievement = resource.data
                        loaded = achievement
                        val detail = achievement?.let(AchievementUiMapper::toDetailUiModel)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                achievement = detail,
                                error = null,
                                isForbidden = false
                            ).withAccess(achievement)
                        }
                    }

                    is Resource.Error -> {
                        val message = resource.message ?: "Terjadi kesalahan"
                        Log.e(TAG, "Error loading achievement $id: $message")
                        loaded = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                achievement = null,
                                error = message,
                                isForbidden = AchievementErrors.isDetailForbidden(message)
                            ).withAccess(null)
                        }
                        if (isRefresh) sendEffect(AchievementDetailEffect.ShowToast(message))
                    }

                    else -> {}
                }
            }
        }
    }

    private fun sendEffect(effect: AchievementDetailEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }

    private companion object {
        const val TAG = "AchievementDetailVM"

        const val APPROVED_STATUS = "APPROVED"
        const val PENDING_STATUS = "PENDING"

        const val MAX_NOTE_LENGTH = 1000
    }
}
