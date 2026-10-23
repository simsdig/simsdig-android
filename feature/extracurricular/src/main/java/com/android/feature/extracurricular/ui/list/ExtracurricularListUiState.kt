package com.android.feature.extracurricular.ui.list

import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.ui.JoinState

data class ExtracurricularListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val all: List<Extracurricular> = emptyList(),
    val query: String = "",
    val error: String? = null,
    val joinStates: Map<String, JoinState> = emptyMap(),
    val serverJoinStates: Map<String, JoinState> = emptyMap(),
    val serverMembershipsLoaded: Boolean = false,
) {
    /** Once the server answers it is the whole truth, absences included; until then recorded outcomes stand in. */
    fun joinStateOf(id: String): JoinState = when {
        serverMembershipsLoaded -> serverJoinStates[id] ?: JoinState.Idle
        else -> joinStates[id] ?: JoinState.Idle
    }

    val visible: List<Extracurricular>
        get() = if (query.isBlank()) {
            all
        } else {
            all.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.shortDescription.contains(query, ignoreCase = true)
            }
        }

    val isEmpty: Boolean get() = !isLoading && error == null && visible.isEmpty()
    val showError: Boolean get() = !isLoading && error != null && all.isEmpty()
}

sealed interface ExtracurricularListEffect {
    data class NavigateToDetail(val slug: String, val id: String) : ExtracurricularListEffect
    data class ShowToast(val message: String) : ExtracurricularListEffect
}
