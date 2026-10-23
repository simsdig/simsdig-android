package com.android.feature.extracurricular.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.extracurricular.data.local.ExtracurricularJoinPreferences
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularsUseCase
import com.android.feature.extracurricular.domain.usecase.GetMyMembershipsUseCase
import com.android.feature.extracurricular.ui.toJoinState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExtracurricularListViewModel(
    private val getExtracurriculars: GetExtracurricularsUseCase,
    private val getMyMemberships: GetMyMembershipsUseCase,
    private val joinPreferences: ExtracurricularJoinPreferences,
    private val getCurrentUser: GetCurrentUserUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtracurricularListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ExtracurricularListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load(refresh = false)
        observeJoinStates()
        loadMemberships(forceRefresh = false)
    }

    /** Collected as a flow: the list stays on the back stack while the detail is open and nothing reloads it. */
    private fun observeJoinStates() {
        viewModelScope.launch {
            val userId = awaitUserId() ?: return@launch
            joinPreferences.statusesFlow(userId).collect { statuses ->
                val states = statuses.mapValues { (_, status) -> status.toJoinState() }
                _uiState.update { it.copy(joinStates = states) }
            }
        }
    }

    private fun loadMemberships(forceRefresh: Boolean) {
        viewModelScope.launch {
            getMyMemberships(forceRefresh).collect { result ->
                if (result !is Resource.Success) return@collect
                val states = result.data.orEmpty()
                    .associate { it.extracurricularId to it.status.toJoinState() }
                _uiState.update { it.copy(serverJoinStates = states, serverMembershipsLoaded = true) }
            }
        }
    }

    private suspend fun awaitUserId(): String? {
        var id: String? = null
        getCurrentUser().collect { resource ->
            if (resource is Resource.Success) id = resource.data?.user?.id
        }
        return id
    }

    fun refresh() {
        load(refresh = true)
        loadMemberships(forceRefresh = true)
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun openDetail(slug: String, id: String) {
        _effect.trySend(ExtracurricularListEffect.NavigateToDetail(slug, id))
    }

    private fun load(refresh: Boolean) {
        viewModelScope.launch {
            getExtracurriculars(forceRefresh = refresh).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(
                            isLoading = !refresh && it.all.isEmpty(),
                            isRefreshing = refresh,
                            error = null,
                        )
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            all = result.data.orEmpty(),
                            error = null,
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(isLoading = false, isRefreshing = false, error = result.message)
                        }
                        _effect.trySend(
                            ExtracurricularListEffect.ShowToast(
                                result.message ?: "Gagal memuat ekstrakurikuler"
                            )
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}
