package com.android.feature.extracurricular.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.extracurricular.data.local.ExtracurricularJoinPreferences
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularDetailUseCase
import com.android.feature.extracurricular.domain.usecase.GetMembershipStatusUseCase
import com.android.feature.extracurricular.domain.usecase.JoinExtracurricularUseCase
import com.android.feature.extracurricular.ui.JoinState
import com.android.feature.extracurricular.ui.toJoinState
import com.android.feature.extracurricular.ui.toJoinStateOrNull
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExtracurricularDetailViewModel(
    private val getDetail: GetExtracurricularDetailUseCase,
    private val joinExtracurricular: JoinExtracurricularUseCase,
    private val getMembershipStatus: GetMembershipStatusUseCase,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val joinPreferences: ExtracurricularJoinPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtracurricularDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ExtracurricularDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var currentSlug: String? = null
    private var currentUserId: String? = null

    init {
        loadCurrentUser()
    }

    fun load(slug: String) {
        if (slug.isBlank()) return
        currentSlug = slug
        viewModelScope.launch {
            getDetail(slug).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = it.detail == null, error = null) }
                    is Resource.Success -> {
                        _uiState.update { it.copy(isLoading = false, detail = result.data, error = null) }
                        result.data?.id?.let { refreshMembership(it) }
                    }
                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                    else -> Unit
                }
            }
        }
    }

    fun retry() {
        currentSlug?.let { load(it) }
    }

    fun onApplyClick() {
        _uiState.update { it.copy(showConfirm = true) }
    }

    fun dismissConfirm() {
        _uiState.update { it.copy(showConfirm = false) }
    }

    fun confirmApply() {
        val id = _uiState.value.detail?.id
        if (id.isNullOrBlank() || _uiState.value.isJoining) {
            _uiState.update { it.copy(showConfirm = false) }
            return
        }
        _uiState.update { it.copy(showConfirm = false, isJoining = true) }
        viewModelScope.launch {
            joinExtracurricular(id).collect { result ->
                when (result) {
                    is Resource.Loading -> Unit

                    is Resource.Success -> {
                        val outcome = result.data
                        val status = when (outcome) {
                            is JoinOutcome.Applied -> outcome.status
                            // 409: already a member or already pending. The API doesn't say
                            // which, and PENDING is the safe reading — an approved member is
                            // corrected by the next readable authenticated record.
                            JoinOutcome.AlreadyApplied -> MemberStatus.PENDING
                            null -> null
                        }
                        val newState = status.toJoinStateOrNull() ?: JoinState.Idle
                        val message = when (outcome) {
                            is JoinOutcome.Applied ->
                                if (outcome.status == MemberStatus.APPROVED) "Kamu berhasil bergabung."
                                else "Pengajuan terkirim. Menunggu persetujuan pembina."
                            JoinOutcome.AlreadyApplied -> "Kamu sudah mengajukan atau terdaftar di ekskul ini."
                            null -> "Terjadi kesalahan"
                        }
                        _uiState.update { it.copy(isJoining = false, joinState = newState) }
                        // Record it — this is the only trace of the request that outlives
                        // the screen, so without it the button resets on the next visit.
                        if (status != null) rememberStatus(id, status)
                        _effect.trySend(ExtracurricularDetailEffect.ShowToast(message, isError = outcome == null))
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isJoining = false) }
                        _effect.trySend(
                            ExtracurricularDetailEffect.ShowToast(
                                result.message ?: "Gagal mengajukan",
                                isError = true,
                            )
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            getCurrentUser().collect { resource ->
                if (resource is Resource.Success) currentUserId = resource.data?.user?.id
            }
        }
    }

    /**
     * Resolve the current student's membership so the button shows "Sudah Bergabung" /
     * "Menunggu Persetujuan" instead of inviting a duplicate request.
     *
     * Two sources, weakest first:
     *  1. the locally recorded join outcome — all a student ever gets, because the
     *     authenticated record below is manager-only for them;
     *  2. the authenticated record — authoritative, but only readable by managers (and
     *     by students if the backend ever opens it up).
     */
    private fun refreshMembership(extracurricularId: String) {
        viewModelScope.launch {
            val userId = awaitUserId() ?: return@launch

            // Replay what we recorded, applied before the network call so the right
            // state is on screen immediately rather than flashing "Ajukan Bergabung".
            joinPreferences.getStatus(userId, extracurricularId)
                ?.toJoinState()
                ?.let { remembered -> _uiState.update { it.copy(joinState = remembered) } }

            getMembershipStatus(extracurricularId, userId).collect { result ->
                if (result is Resource.Success) {
                    val status = result.data
                    if (status != null) {
                        _uiState.update { it.copy(joinState = status.toJoinState()) }
                        joinPreferences.setStatus(userId, extracurricularId, status)
                    } else {
                        // Authoritative "not a member at all" — drop a stale local record
                        // (e.g. the request was rejected and the member row removed).
                        joinPreferences.clearStatus(userId, extracurricularId)
                        _uiState.update { it.copy(joinState = JoinState.Idle) }
                    }
                }
                // Error (403 for students) → the recorded value above stands.
            }
        }
    }

    private suspend fun rememberStatus(extracurricularId: String, status: MemberStatus) {
        val userId = awaitUserId() ?: return
        joinPreferences.setStatus(userId, extracurricularId, status)
    }


    private suspend fun awaitUserId(): String? {
        currentUserId?.let { return it }
        var id: String? = null
        getCurrentUser().collect { resource ->
            if (resource is Resource.Success) id = resource.data?.user?.id
        }
        currentUserId = id
        return id
    }

}
