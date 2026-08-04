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

    /** Cached so [refreshAccess] can be re-run when either half of the answer arrives. */
    private var canJoin = false
    private var isAdvisorSomewhere = false
    private var managesEveryClub = false

    init {
        loadCurrentUser()
        observeAccess()
    }

    /**
     * [id] comes from the list the reader tapped, and only matters for an advisor: the student
     * route is keyed by slug, the advisor's by id. Absent when the screen was opened without it.
     */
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
        // `canJoin` is rechecked here and not only at the button: the sheet outlives the tap, and
        // a permission that narrowed underneath it would otherwise send a request the server 403s.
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
                            // 409: a member row already exists — pending, approved or rejected,
                            // the API doesn't say which. PENDING is only a placeholder until
                            // the `me` refetch below replaces it with the real status.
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
                        // Re-read `me` so a 409 settles on the status the server actually holds.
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
                    // Ownership is half identity, half permission — this is the identity half.
                    refreshAccess()
                }
            }
        }
    }

    /**
     * Who this reader is to this club.
     *
     * Applying is gated on `submit:extracurricular` **exactly**: the server tests it with a literal
     * `checkPermission`, not through CASL, so an admin holding `manage:all` is refused by
     * `POST .../join` all the same and must not be shown a button that 403s.
     *
     * Managing is the reverse — it goes through CASL, so `manage:extracurricular` (and `manage:all`
     * above it) reaches every club, while a plain `own:extracurricular` holder reaches only the
     * clubs they advise. The server checks that second half itself; the app checks it too so the
     * action does not appear on a club it would be refused for.
     */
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
            // A null advisorId is the student projection saying nothing about ownership, which is
            // not the same as saying nobody owns it — so it closes the door rather than opening it.
            val advisorId = state.detail?.advisorId
            val isThisClubsAdvisor = advisorId != null && advisorId == currentUserId
            state.copy(
                canJoin = canJoin,
                canManage = state.detail != null &&
                    (managesEveryClub || (isAdvisorSomewhere && isThisClubsAdvisor)),
            )
        }
    }

    /**
     * Resolve the current student's membership so the button shows "Sudah Bergabung" /
     * "Menunggu Persetujuan" / "Pengajuan Ditolak" instead of inviting a duplicate request.
     *
     * Two sources, weakest first:
     *  1. the locally recorded join outcome — instant, and all that is left when the network
     *     is gone;
     *  2. `GET api/extracurriculars/me` — authoritative, and readable by every user who can
     *     join at all, since it is gated on the same `submit:extracurricular`.
     */
    private fun refreshMembership(extracurricularId: String) {
        viewModelScope.launch {
            val userId = awaitUserId() ?: return@launch

            // Replay what we recorded, applied before the network call so the right
            // state is on screen immediately rather than flashing "Ajukan Bergabung".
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
                        // Authoritative "not a member at all" — drop a stale local record
                        // (e.g. the advisor removed the row after a rejection).
                        joinPreferences.clearStatus(userId, extracurricularId)
                        _uiState.update { it.copy(joinState = JoinState.Idle, rejectionNote = null) }
                    }
                }
                // Error (403 for a pembina, or no connection) → the recorded value stands.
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
