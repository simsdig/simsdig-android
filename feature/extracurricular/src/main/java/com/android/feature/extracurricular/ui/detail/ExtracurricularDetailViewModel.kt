package com.android.feature.extracurricular.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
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
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtracurricularDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ExtracurricularDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var currentSlug: String? = null
    private var currentClubId: String? = null
    private var currentUserId: String? = null

    private var canJoin = false
    private var isAdvisorSomewhere = false
    private var managesEveryClub = false

    init {
        loadCurrentUser()
        observeAccess()
    }

    fun load(slug: String, id: String? = null) {
        if (slug.isBlank()) return
        currentSlug = slug
        currentClubId = id?.takeIf { it.isNotBlank() } ?: currentClubId
        viewModelScope.launch {
            getDetail(slug, currentClubId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = it.detail == null, error = null) }
                    is Resource.Success -> {
                        _uiState.update { it.copy(isLoading = false, detail = result.data, error = null) }
                        refreshAccess()
                        result.data?.id?.let { refreshMembership(it) }
                    }
                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                    else -> Unit
                }
            }
        }
    }

    fun retry() {
        currentSlug?.let { load(it, currentClubId) }
    }

    fun onApplyClick() {
        _uiState.update { it.copy(showConfirm = true) }
    }

    fun dismissConfirm() {
        _uiState.update { it.copy(showConfirm = false) }
    }

    fun confirmApply() {
        val id = _uiState.value.detail?.id
        // `canJoin` is rechecked: the sheet outlives the tap, and a narrowed permission would send a request the server 403s.
        if (id.isNullOrBlank() || _uiState.value.isJoining || !_uiState.value.canJoin) {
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
                        if (status != null) rememberStatus(id, status)
                        _effect.trySend(ExtracurricularDetailEffect.ShowToast(message, isError = outcome == null))
                        if (outcome != null) refreshMembership(id)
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
                if (resource is Resource.Success) {
                    currentUserId = resource.data?.user?.id
                    refreshAccess()
                }
            }
        }
    }

    /** Applying needs `submit:extracurricular` exactly (literal check, not CASL): `manage:all` is refused. Managing goes through CASL; the server also checks the advised club. */
    private fun observeAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                canJoin = ability.canExactly(AccessCatalog.submitExtracurricular)
                isAdvisorSomewhere = ability.can(AccessCatalog.ownExtracurricular)
                managesEveryClub = ability.can(AccessCatalog.manageExtracurricular)
                refreshAccess()
            }
        }
    }

    private fun refreshAccess() {
        _uiState.update { state ->
            val advisorId = state.detail?.advisorId
            val isThisClubsAdvisor = advisorId != null && advisorId == currentUserId
            state.copy(
                canJoin = canJoin,
                canManage = state.detail != null &&
                    (managesEveryClub || (isAdvisorSomewhere && isThisClubsAdvisor)),
            )
        }
    }

    private fun refreshMembership(extracurricularId: String) {
        viewModelScope.launch {
            val userId = awaitUserId() ?: return@launch

            joinPreferences.getStatus(userId, extracurricularId)
                ?.toJoinState()
                ?.let { remembered -> _uiState.update { it.copy(joinState = remembered) } }

            getMembershipStatus(extracurricularId).collect { result ->
                if (result is Resource.Success) {
                    val membership = result.data
                    if (membership != null) {
                        _uiState.update {
                            it.copy(
                                joinState = membership.status.toJoinState(),
                                rejectionNote = membership.rejectionNote,
                            )
                        }
                        joinPreferences.setStatus(userId, extracurricularId, membership.status)
                    } else {
                        joinPreferences.clearStatus(userId, extracurricularId)
                        _uiState.update { it.copy(joinState = JoinState.Idle, rejectionNote = null) }
                    }
                }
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
