package com.android.feature.directory.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.domain.DirectoryChangeSignal
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.usecase.GetDirectoryPersonDetailUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DirectoryDetailViewModel(
    private val getPersonDetail: GetDirectoryPersonDetailUseCase,
    private val sessionRepository: SessionRepository,
    private val changes: DirectoryChangeSignal,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DirectoryDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<DirectoryDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null
    private var args: Args? = null

    init {
        // The edit form saves and pops; this screen is what the operator lands back on, so it has
        // to be showing the record they just changed rather than the one they opened.
        viewModelScope.launch {
            changes.changes.collect { fetch(refresh = true) }
        }
    }

    fun load(kind: DirectoryKind, profileId: String, userId: String) {
        val next = Args(kind, profileId, userId)
        if (args == next && _uiState.value.detail != null) return
        args = next
        fetch(refresh = false)
    }

    fun refresh() = fetch(refresh = true)

    fun retry() = fetch(refresh = false)

    private fun fetch(refresh: Boolean) {
        val current = args ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // `manage:user` is what unlocks the account record and the roles, and it is *not*
            // implied by manage:student/teacher/staff — Core's Operator role holds the three and
            // not this one. Asking first avoids a 403 the reader would never see anyway.
            val withAccount = sessionRepository.getAbilityFlow().first().can(AccessCatalog.manageUser)
            // The same permission decides whether the Edit action is reachable at all.
            _uiState.update { it.copy(canEdit = withAccount) }
            getPersonDetail(
                kind = current.kind,
                profileId = current.profileId,
                userId = current.userId,
                withAccount = withAccount,
            ).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(
                            loading = !refresh && it.detail == null,
                            refreshing = refresh,
                            error = null,
                        )
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(loading = false, refreshing = false, detail = result.data, error = null)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(loading = false, refreshing = false, error = result.message) }
                        _effect.trySend(
                            DirectoryDetailEffect.ShowToast(
                                result.message ?: "Gagal memuat data pengguna",
                                ToastType.ERROR,
                            ),
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    private data class Args(val kind: DirectoryKind, val profileId: String, val userId: String)
}
